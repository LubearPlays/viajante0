package com.luverso.viajante0.entity;

import com.luverso.viajante0.config.Viajante0Config;
import com.luverso.viajante0.director.HorrorEvents;
import com.luverso.viajante0.director.ProgressionState;
import com.luverso.viajante0.director.Viajante0Director;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Viajante 0 (V2).
 *  OBSERVANDO   (fase 2): fica longe, com a cabeça torta; cada vez que você desvia o olhar e volta, está MAIS PERTO.
 *  INVESTIGANDO (fase 3): só se move quando você NÃO está olhando; congela se você encara.
 *  PERSEGUINDO  (fase 4): persegue sem parar, mais rápido se você não olha; some e reaparece atrás de você se travar.
 *  MANIPULANDO: dispara eventos de terror perto do jogador.
 * Não pode ser morto. Não é salvo no mundo.
 */
public class Viajante0Entity extends PathAwareEntity {
    public enum State { OBSERVANDO, INVESTIGANDO, MANIPULANDO, PERSEGUINDO, DESAPARECENDO }

    private static final TrackedData<Integer> STATE =
            DataTracker.registerData(Viajante0Entity.class, TrackedDataHandlerRegistry.INTEGER);

    private int stateTicks, lookedTicks, noPlayerTicks, stuckChecks, blinks, hbTimer;
    private boolean wasSeen;
    private Vec3d lastCheckPos = Vec3d.ZERO;

    public Viajante0Entity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        this.setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.32)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(STATE, State.OBSERVANDO.ordinal());
    }

    public State getState() { return State.values()[this.dataTracker.get(STATE)]; }

    public void setState(State s) {
        this.dataTracker.set(STATE, s.ordinal());
        this.stateTicks = 0;
        this.lookedTicks = 0;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        return source.isOf(DamageTypes.OUT_OF_WORLD) ? super.damage(source, amount) : false;
    }

    @Override
    public boolean shouldSave() { return false; }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) { return false; }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient || !(this.getWorld() instanceof ServerWorld sw)) return;
        think(sw);
    }

    private boolean isSeenBy(PlayerEntity p) {
        Vec3d look = p.getRotationVec(1f).normalize();
        Vec3d to = this.getEyePos().subtract(p.getEyePos()).normalize();
        return look.dotProduct(to) > 0.92 && p.canSee(this);
    }

    private void think(ServerWorld sw) {
        stateTicks++;
        Viajante0Config cfg = Viajante0Config.INSTANCE;
        PlayerEntity target = sw.getClosestPlayer(this, 96);
        if (target == null || target.isSpectator()) {
            if (++noPlayerTicks > 100) vanishNow(sw);
            return;
        }
        noPlayerTicks = 0;

        ProgressionState st = ProgressionState.get(sw.getServer());
        int phase = Viajante0Director.phase(st);
        double dist = this.distanceTo(target);
        boolean seen = isSeenBy(target);
        boolean canChase = cfg.terrorIntensity >= 0.3;
        boolean canManipulate = cfg.terrorIntensity >= 0.15;

        heartbeat(sw, target, dist, phase);

        switch (getState()) {
            case OBSERVANDO -> {
                this.getNavigation().stop();
                this.lookAtEntity(target, 30f, 30f);
                lookedTicks = seen ? lookedTicks + 1 : Math.max(0, lookedTicks - 1);
                if (wasSeen && !seen && stateTicks > 20) relocateCloser(sw, target, dist);
                if (getState() == State.OBSERVANDO) {
                    if (lookedTicks > 25) {
                        setState(State.DESAPARECENDO);
                    } else if (phase >= 3 && canChase && stateTicks > 100) {
                        setState(phase >= 4 ? State.PERSEGUINDO : State.INVESTIGANDO);
                    } else if (stateTicks > 400 && canManipulate && random.nextInt(400) == 0) {
                        setState(State.MANIPULANDO);
                    } else if (stateTicks > 900) {
                        setState(State.DESAPARECENDO);
                    }
                }
            }
            case INVESTIGANDO -> {
                if (seen) {
                    // congela enquanto é observado
                    this.getNavigation().stop();
                    this.setVelocity(0, this.getVelocity().y, 0);
                    this.lookAtEntity(target, 60f, 60f);
                    if (++lookedTicks > 240) setState(State.DESAPARECENDO);
                } else {
                    lookedTicks = Math.max(0, lookedTicks - 2);
                    this.lookAtEntity(target, 60f, 60f);
                    if (stateTicks % 5 == 0) this.getNavigation().startMovingTo(target, phase >= 4 ? 1.5 : 1.25);
                }
                if (dist < 2.5) catchPlayer(sw, target, phase);
                else if (stateTicks > 1200) setState(State.DESAPARECENDO);
            }
            case MANIPULANDO -> {
                this.getNavigation().stop();
                if (stateTicks == 1 && target instanceof ServerPlayerEntity sp) HorrorEvents.fireRandom(sp, Math.max(2, phase));
                if (stateTicks > 80) setState(State.DESAPARECENDO);
            }
            case PERSEGUINDO -> {
                this.lookAtEntity(target, 60f, 60f);
                if (stateTicks % 5 == 0) this.getNavigation().startMovingTo(target, seen ? 1.0 : 1.3);
                if (stateTicks % 20 == 0) {
                    if (this.getPos().squaredDistanceTo(lastCheckPos) < 0.25) stuckChecks++; else stuckChecks = 0;
                    lastCheckPos = this.getPos();
                    if (stuckChecks >= 2) {
                        stuckChecks = 0;
                        if (blinks < 2) { blinks++; blinkBehind(sw, target); } else setState(State.DESAPARECENDO);
                    }
                }
                if (dist < 2.5) catchPlayer(sw, target, phase);
                else if (stateTicks > 700) setState(State.DESAPARECENDO);
            }
            case DESAPARECENDO -> {
                this.getNavigation().stop();
                if (stateTicks == 1) puff(sw, 30);
                if (stateTicks >= 20) vanishNow(sw);
            }
        }
        wasSeen = seen;
    }

    /** Cada vez que o jogador desvia o olhar, ele fica ~28% mais perto. */
    private void relocateCloser(ServerWorld sw, PlayerEntity t, double dist) {
        double nd = dist * 0.72;
        if (nd < 9) { setState(State.DESAPARECENDO); return; }
        Vec3d d = this.getPos().subtract(t.getPos());
        Vec3d dir = new Vec3d(d.x, 0, d.z).normalize();
        int x = (int) Math.floor(t.getX() + dir.x * nd);
        int z = (int) Math.floor(t.getZ() + dir.z * nd);
        if (!sw.isChunkLoaded(x >> 4, z >> 4)) return;
        BlockPos s = Viajante0Director.findStand(sw, x, z, t.getBlockY());
        if (s == null) return;
        this.refreshPositionAndAngles(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, this.getYaw(), 0f);
        this.getNavigation().stop();
    }

    /** Se travar na perseguição, reaparece atrás do jogador. */
    private void blinkBehind(ServerWorld sw, PlayerEntity t) {
        double yaw = Math.toRadians(t.getYaw());
        int x = (int) Math.floor(t.getX() + Math.sin(yaw) * 9);
        int z = (int) Math.floor(t.getZ() - Math.cos(yaw) * 9);
        if (!sw.isChunkLoaded(x >> 4, z >> 4)) { setState(State.DESAPARECENDO); return; }
        BlockPos s = Viajante0Director.findStand(sw, x, z, t.getBlockY());
        if (s == null) { setState(State.DESAPARECENDO); return; }
        puff(sw, 15);
        this.refreshPositionAndAngles(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, this.getYaw(), 0f);
        this.getNavigation().stop();
    }

    /** Batimento cardíaco que acelera e fica mais alto conforme ele se aproxima. */
    private void heartbeat(ServerWorld sw, PlayerEntity t, double dist, int phase) {
        if (phase < 2) return;
        double range = phase >= 3 ? 50 : 32;
        if (dist > range) return;
        if (--hbTimer > 0) return;
        hbTimer = (int) Math.max(12, Math.min(60, dist * 1.3));
        float vol = (float) Math.min(1.4, 0.4 + (range - dist) / range);
        sw.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ENTITY_WARDEN_HEARTBEAT,
                SoundCategory.AMBIENT, (float) (vol * Viajante0Config.INSTANCE.soundVolume), 1.0f);
    }

    private void catchPlayer(ServerWorld sw, PlayerEntity t, int phase) {
        Viajante0Config cfg = Viajante0Config.INSTANCE;
        sw.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ENTITY_WARDEN_ROAR,
                SoundCategory.HOSTILE, (float) (0.9 * cfg.soundVolume), 0.6f);
        t.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 160, 0));
        t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
        if (!cfg.reduceFlashes) {
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 50, 0));
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 120, 0));
        }
        // Dói, mas nunca mata: só causa dano se o jogador tiver mais de 4 corações.
        if (phase >= 3 && cfg.terrorIntensity >= 0.5 && t.getHealth() > 8f) {
            t.damage(this.getDamageSources().mobAttack(this), 4f);
        }
        setState(State.DESAPARECENDO);
    }

    private void puff(ServerWorld sw, int count) {
        if (Viajante0Config.INSTANCE.reduceVisualEffects) count /= 4;
        sw.spawnParticles(ParticleTypes.PORTAL, getX(), getY() + 1.2, getZ(), count, 0.3, 0.9, 0.3, 0.2);
    }

    private void vanishNow(ServerWorld sw) {
        ProgressionState st = ProgressionState.get(sw.getServer());
        st.lastManifestation = st.ticks;
        st.markDirty();
        this.discard();
    }
}
