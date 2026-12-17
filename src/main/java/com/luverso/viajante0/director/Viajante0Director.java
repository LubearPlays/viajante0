package com.luverso.viajante0.director;

import com.luverso.viajante0.config.Viajante0Config;
import com.luverso.viajante0.entity.ModEntities;
import com.luverso.viajante0.entity.Viajante0Entity;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.*;

/** Fases, eventos, agendador e spawn. Roda só no servidor. */
public class Viajante0Director {
    private static final Random RNG = Random.create();
    // cooldown de aparição da entidade por fase (ticks). Fase 1: sem entidade, só eventos.
    private static final long[] BASE_COOLDOWN = {0, 0, 3000, 1800, 900};
    // intervalo entre eventos de terror por fase (ticks)
    private static final int[] EV_LO = {0, 1200, 600, 400, 200};
    private static final int[] EV_SPAN = {0, 1200, 900, 600, 400};

    private record Task(long at, Runnable r) {}
    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<UUID, Long> NEXT_EVENT = new HashMap<>();

    public static void schedule(MinecraftServer server, int delayTicks, Runnable r) {
        TASKS.add(new Task(server.getTicks() + delayTicks, r));
    }

    public static void clear() { TASKS.clear(); NEXT_EVENT.clear(); }

    private static void runTasks(MinecraftServer server) {
        if (TASKS.isEmpty()) return;
        long now = server.getTicks();
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext();) {
            Task t = it.next();
            if (t.at() <= now) { due.add(t); it.remove(); }
        }
        for (Task t : due) {
            try { t.r().run(); } catch (Exception ex) { System.err.println("[viajante0] tarefa falhou: " + ex); }
        }
    }

    public static int phase(ProgressionState st) {
        long dur = Viajante0Config.INSTANCE.durationMinutes * 1200L;
        if (st.rescueDone || st.ticks >= dur) return 5;
        return 1 + (int) (st.ticks * 4 / dur);
    }

    public static long quarterTicks() {
        return Viajante0Config.INSTANCE.durationMinutes * 1200L / 4;
    }

    public static void tick(MinecraftServer server) {
        runTasks(server);
        if (server.getTicks() % 20 != 0) return;
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        if (players.isEmpty()) return;
        ProgressionState st = ProgressionState.get(server);
        if (st.rescueDone) return;

        int before = phase(st);
        st.ticks += 20;
        st.markDirty();
        int after = phase(st);

        if (after != before) announce(server, players, after);
        if (after == 5) { Rescue.start(server, st); return; }

        long now = server.getTicks();
        Viajante0Config cfg = Viajante0Config.INSTANCE;
        for (ServerPlayerEntity pl : players) {
            if (pl.isSpectator() || pl.isDead()) continue;
            Long next = NEXT_EVENT.get(pl.getUuid());
            if (next == null) { NEXT_EVENT.put(pl.getUuid(), now + 600 + RNG.nextInt(600)); continue; }
            if (now >= next) {
                HorrorEvents.fireRandom(pl, after);
                long delay = (long) ((EV_LO[after] + RNG.nextInt(EV_SPAN[after])) / cfg.spawnFrequency);
                NEXT_EVENT.put(pl.getUuid(), now + delay);
            }
        }

        if (after < 2) return;
        ServerPlayerEntity p = players.get(RNG.nextInt(players.size()));
        if (!(p.getWorld() instanceof ServerWorld w) || w.getRegistryKey() != World.OVERWORLD) return;
        if (!w.getEntitiesByType(ModEntities.VIAJANTE0, e -> true).isEmpty()) return;
        long cooldown = (long) (BASE_COOLDOWN[after] / cfg.spawnFrequency);
        if (st.ticks - st.lastManifestation < cooldown) return;
        if (RNG.nextFloat() > 0.25f) return;
        spawnNear(p, st);
    }

    /** Procura um chão válido (bloco sólido + 3 de ar) perto da altura de referência. */
    public static BlockPos findStand(ServerWorld w, int x, int z, int refY) {
        for (int dy = 4; dy >= -8; dy--) {
            BlockPos p = new BlockPos(x, refY + dy, z);
            if (w.getBlockState(p.down()).isSolidBlock(w, p.down())
                    && w.getBlockState(p).isAir() && w.getBlockState(p.up()).isAir() && w.getBlockState(p.up(2)).isAir())
                return p;
        }
        return null;
    }

    public static boolean spawnNear(ServerPlayerEntity p, ProgressionState st) {
        ServerWorld w = p.getServerWorld();
        Viajante0Config cfg = Viajante0Config.INSTANCE;
        int ph = Math.max(2, Math.min(4, phase(st)));
        if (cfg.terrorIntensity < 0.3) ph = 2;
        else if (cfg.terrorIntensity < 0.6) ph = Math.min(ph, 3);

        double minD, maxD, offLo, offHi;
        if (ph == 2)      { minD = 26; maxD = 38; offLo = 60;  offHi = 120; } // visão periférica
        else if (ph == 3) { minD = 20; maxD = 30; offLo = 30;  offHi = 180; }
        else              { minD = 14; maxD = 22; offLo = 120; offHi = 180; } // quase atrás

        for (int i = 0; i < 10; i++) {
            double off = Math.toRadians((offLo + RNG.nextDouble() * (offHi - offLo)) * (RNG.nextBoolean() ? 1 : -1));
            double th = Math.toRadians(p.getYaw()) + off;
            double d = minD + RNG.nextDouble() * (maxD - minD);
            int x = (int) Math.floor(p.getX() - Math.sin(th) * d);
            int z = (int) Math.floor(p.getZ() + Math.cos(th) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            BlockPos s = findStand(w, x, z, p.getBlockY());
            if (s == null) continue;
            Viajante0Entity e = ModEntities.VIAJANTE0.create(w);
            if (e == null) return false;
            e.refreshPositionAndAngles(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0, 0);
            if (ph == 2) e.setState(Viajante0Entity.State.OBSERVANDO);
            else if (ph == 3) e.setState(Viajante0Entity.State.INVESTIGANDO);
            else e.setState(RNG.nextBoolean() ? Viajante0Entity.State.PERSEGUINDO : Viajante0Entity.State.INVESTIGANDO);
            w.spawnEntity(e);
            st.lastManifestation = st.ticks;
            st.markDirty();
            return true;
        }
        return false;
    }

    private static void announce(MinecraftServer server, List<ServerPlayerEntity> players, int phase) {
        String msg = switch (phase) {
            case 2 -> "Você não está sozinho.";
            case 3 -> "Ele já esteve aqui.";
            case 4 -> "Continue vivo.";
            default -> "Algo está errado.";
        };
        for (ServerPlayerEntity pl : players) pl.sendMessage(Text.literal(msg).formatted(Formatting.DARK_RED), true);
        if (phase == 2) HorrorEvents.fakeJoin(server);
    }

    public static void removeAll(MinecraftServer server) {
        for (ServerWorld w : server.getWorlds()) {
            for (Entity e : w.getEntitiesByType(ModEntities.VIAJANTE0, x -> true)) e.discard();
        }
    }
}
