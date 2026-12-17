package com.luverso.viajante0.director;

import com.luverso.viajante0.config.Viajante0Config;
import com.luverso.viajante0.entity.ModEntities;
import com.luverso.viajante0.entity.Viajante0Entity;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.List;

/** Controla fases, mensagens e quando o Viajante 0 pode aparecer. Roda só no servidor. */
public class Viajante0Director {
    private static final Random RNG = Random.create();
    private static final long[] BASE_COOLDOWN = {0, 6000, 4800, 3600, 1800}; // ticks, por fase (1-4)

    public static int phase(ProgressionState st) {
        long dur = Viajante0Config.INSTANCE.durationMinutes * 1200L;
        if (st.rescueDone || st.ticks >= dur) return 5;
        return 1 + (int) (st.ticks * 4 / dur);
    }

    public static long quarterTicks() {
        return Viajante0Config.INSTANCE.durationMinutes * 1200L / 4;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        if (players.isEmpty()) return;
        ProgressionState st = ProgressionState.get(server);
        if (st.rescueDone) return;

        int before = phase(st);
        st.ticks += 20;
        st.markDirty();
        int after = phase(st);

        if (after != before) announce(players, after);
        if (after == 5) {
            Rescue.start(server, st);
            return;
        }

        ServerPlayerEntity p = players.get(RNG.nextInt(players.size()));
        if (!(p.getWorld() instanceof ServerWorld w) || w.getRegistryKey() != World.OVERWORLD) return;
        if (!w.getEntitiesByType(ModEntities.VIAJANTE0, e -> true).isEmpty()) return;

        long cooldown = (long) (BASE_COOLDOWN[after] / Viajante0Config.INSTANCE.spawnFrequency);
        if (st.ticks - st.lastManifestation < cooldown) return;
        if (RNG.nextFloat() > 0.25f) return;
        spawnNear(p, st);
    }

    public static boolean spawnNear(ServerPlayerEntity p, ProgressionState st) {
        ServerWorld w = p.getServerWorld();
        int phase = phase(st);
        double minD = phase >= 4 ? 18 : 28;
        double maxD = phase >= 4 ? 30 : 42;
        for (int i = 0; i < 8; i++) {
            double ang = RNG.nextDouble() * Math.PI * 2;
            double d = minD + RNG.nextDouble() * (maxD - minD);
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!w.getFluidState(pos.down()).isEmpty()) continue;
            Viajante0Entity e = ModEntities.VIAJANTE0.create(w);
            if (e == null) return false;
            e.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0, 0);
            w.spawnEntity(e);
            st.lastManifestation = st.ticks;
            st.markDirty();
            return true;
        }
        return false;
    }

    private static void announce(List<ServerPlayerEntity> players, int phase) {
        String msg = switch (phase) {
            case 2 -> "Você não está sozinho.";
            case 3 -> "Ele já esteve aqui.";
            case 4 -> "Continue vivo.";
            default -> "Não confie no que está vendo.";
        };
        for (ServerPlayerEntity pl : players) pl.sendMessage(Text.literal(msg), true);
    }

    public static void removeAll(MinecraftServer server) {
        for (ServerWorld w : server.getWorlds()) {
            for (Entity e : w.getEntitiesByType(ModEntities.VIAJANTE0, x -> true)) e.discard();
        }
    }
}
