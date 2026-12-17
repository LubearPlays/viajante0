package com.luverso.viajante0.director;

import com.luverso.viajante0.config.Viajante0Config;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/** Eventos de terror psicológico que acontecem SEM a entidade aparecer. */
public class HorrorEvents {
    private static final Random RNG = Random.create();

    private enum Ev {
        FOOTSTEPS(1, 4), DOOR(1, 3), BREATH(1, 3), CAVE(1, 3), KNOCK(1, 3),
        FAKE_JOIN(2, 2), DARK_PULSE(2, 3), FAKE_CHAT(3, 3), HEART_BURST(3, 2);
        final int minPhase, weight;
        Ev(int minPhase, int weight) { this.minPhase = minPhase; this.weight = weight; }
    }

    private static final String[] CHAT = {
            "atrás de você.", "eu consigo te ver.", "não olhe agora.",
            "por que você parou?", "continue andando.", "ele ainda não chegou."
    };

    public static void fireRandom(ServerPlayerEntity p, int phase) {
        Viajante0Config cfg = Viajante0Config.INSTANCE;
        List<Ev> pool = new ArrayList<>();
        for (Ev e : Ev.values()) {
            if (e.minPhase > phase) continue;
            if (e == Ev.FAKE_CHAT && cfg.terrorIntensity < 0.5) continue;
            if (e == Ev.DARK_PULSE && cfg.reduceVisualEffects) continue;
            for (int i = 0; i < e.weight; i++) pool.add(e);
        }
        if (pool.isEmpty()) return;
        fire(p, pool.get(RNG.nextInt(pool.size())));
    }

    private static void fire(ServerPlayerEntity p, Ev e) {
        switch (e) {
            case FOOTSTEPS -> footsteps(p);
            case DOOR -> { if (!door(p)) knock(p); }
            case BREATH -> breath(p);
            case CAVE -> sound(p, SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, p.getX(), p.getY(), p.getZ(), 1.0f, 0.7f);
            case KNOCK -> knock(p);
            case FAKE_JOIN -> fakeJoin(p.getServer());
            case DARK_PULSE -> {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 100, 0, false, false));
                sound(p, SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, p.getX(), p.getY(), p.getZ(), 1.0f, 0.5f);
            }
            case FAKE_CHAT -> p.sendMessage(Text.literal("<Viajante0> " + CHAT[RNG.nextInt(CHAT.length)]), false);
            case HEART_BURST -> heartBurst(p);
        }
    }

    private static void sound(ServerPlayerEntity p, SoundEvent ev, SoundCategory cat, double x, double y, double z, float vol, float pitch) {
        p.getServerWorld().playSound(null, x, y, z, ev, cat, (float) (vol * Viajante0Config.INSTANCE.soundVolume), pitch);
    }

    /** Passos atrás do jogador que se aproximam e param de repente. */
    private static void footsteps(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        MinecraftServer s = w.getServer();
        int steps = 7 + RNG.nextInt(4);
        for (int i = 0; i < steps; i++) {
            final int idx = i;
            Viajante0Director.schedule(s, 6 + i * 9, () -> {
                if (p.isRemoved() || p.isDead()) return;
                double dist = Math.max(3.0, 13 - idx * 1.1);
                double yaw = Math.toRadians(p.getYaw());
                double bx = p.getX() + Math.sin(yaw) * dist + (RNG.nextDouble() - 0.5) * 1.2;
                double bz = p.getZ() - Math.cos(yaw) * dist + (RNG.nextDouble() - 0.5) * 1.2;
                BlockState under = w.getBlockState(BlockPos.ofFloored(bx, p.getY() - 0.5, bz));
                if (under.isAir()) under = w.getBlockState(p.getBlockPos().down());
                SoundEvent step = under.getSoundGroup().getStepSound();
                sound(p, step, SoundCategory.PLAYERS, bx, p.getY(), bz, 0.7f, 0.9f + RNG.nextFloat() * 0.2f);
            });
        }
        Viajante0Director.schedule(s, 6 + steps * 9 + 30, () -> { if (!p.isRemoved()) breath(p); });
    }

    /** Respiração perto do ouvido, atrás do jogador. */
    private static void breath(ServerPlayerEntity p) {
        for (int i = 0; i < 3; i++) {
            Viajante0Director.schedule(p.getServer(), i * 26, () -> {
                if (p.isRemoved() || p.isDead()) return;
                double yaw = Math.toRadians(p.getYaw());
                sound(p, SoundEvents.ENTITY_PLAYER_BREATH, SoundCategory.AMBIENT,
                        p.getX() + Math.sin(yaw) * 1.5, p.getY() + 1.5, p.getZ() - Math.cos(yaw) * 1.5, 1.0f, 0.6f);
            });
        }
    }

    private static void knock(ServerPlayerEntity p) {
        double ang = RNG.nextDouble() * Math.PI * 2;
        double x = p.getX() + Math.cos(ang) * 5, z = p.getZ() + Math.sin(ang) * 5;
        for (int i = 0; i < 3; i++) {
            Viajante0Director.schedule(p.getServer(), i * 12, () -> {
                if (!p.isRemoved()) sound(p, SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.AMBIENT, x, p.getY() + 1, z, 0.8f, 0.8f);
            });
        }
    }

    /** Abre uma porta de madeira por perto (inofensivo; a porta só fica aberta). */
    private static boolean door(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        List<BlockPos> doors = new ArrayList<>();
        BlockPos c = p.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(c.add(-12, -4, -12), c.add(12, 4, 12))) {
            BlockState st = w.getBlockState(pos);
            if (st.getBlock() instanceof DoorBlock && st.getBlock() != Blocks.IRON_DOOR
                    && st.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER && !st.get(DoorBlock.OPEN)
                    && pos.getSquaredDistance(c) > 9) {
                doors.add(pos.toImmutable());
            }
        }
        if (doors.isEmpty()) return false;
        BlockPos pos = doors.get(RNG.nextInt(doors.size()));
        BlockState st = w.getBlockState(pos);
        ((DoorBlock) st.getBlock()).setOpen(null, w, st, pos, true);
        return true;
    }

    /** "Viajante0 entrou no jogo" e, depois, "saiu do jogo". */
    public static void fakeJoin(MinecraftServer server) {
        server.getPlayerManager().broadcast(Text.translatable("multiplayer.player.joined", "Viajante0").formatted(Formatting.YELLOW), false);
        Viajante0Director.schedule(server, 100 + RNG.nextInt(200), () ->
                server.getPlayerManager().broadcast(Text.translatable("multiplayer.player.left", "Viajante0").formatted(Formatting.YELLOW), false));
    }

    /** Batimentos cardíacos acelerando, sem ninguém à vista. */
    private static void heartBurst(ServerPlayerEntity p) {
        int t = 0;
        int gap = 26;
        for (int i = 0; i < 12; i++) {
            Viajante0Director.schedule(p.getServer(), t, () -> {
                if (!p.isRemoved() && !p.isDead())
                    sound(p, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, p.getX(), p.getY(), p.getZ(), 1.2f, 1.0f);
            });
            t += gap;
            gap = Math.max(10, gap - 1);
        }
    }
}
