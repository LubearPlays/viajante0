package com.luverso.viajante0.entity;

import com.luverso.viajante0.config.Viajante0Config;
import com.luverso.viajante0.director.Viajante0Director;
import com.luverso.viajante0.director.ProgressionState;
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
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Viajante 0. Estado ESPERANDO vive no Director (cooldown sem entidade em campo).
 * A entidade não é salva no mundo e não pode ser morta (exceto pelo void).
 */
public class Viajante0Entity extends PathAwareEntity {
    public enum State { OBSERVANDO, INVESTIGANDO, MANIPULANDO, PERSEGUINDO, DESAPARECENDO }

    private static final TrackedData<Integer> STATE =
            DataTracker.registerData(Viajante0Entity.class, TrackedDataHandlerRegistry.INTEGER);

    private int stateTicks, lookedTicks, noPlayerTicks, stuckChecks;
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
        boolean canManipulate = cfg.terrorIntensity >= 0.15;
        boolean canChase = phase >= 3 && cfg.terrorIntensity >= 0.3;
        double dist = this.distanceTo(target);
        boolean seen = isSeenBy(target);

        switch (getState()) {
            case OBSERVANDO -> {
                this.getNavigation().stop();
                this.lookAtEntity(target, 30f, 30f);
                lookedTicks = seen ? lookedTicks + 1 : Math.max(0, lookedTicks - 1);
                if (lookedTicks > 60 || stateTicks > 900) setState(State.DESAPARECENDO);
                else if (phase >= 2 && stateTicks > 200 + random.nextInt(200)) setState(State.INVESTIGANDO);
            }
            case INVESTIGANDO -> {
                this.lookAtEntity(target, 30f, 30f);
                if (dist > 16) {
                    if (stateTicks % 10 == 0) this.getNavigation().startMovingTo(target, 0.7);
                } else this.getNavigation().stop();
                if (seen && dist < 24) {
                    setState(canChase && random.nextFloat() < 0.6f ? State.PERSEGUINDO : State.DESAPARECENDO);
                } else if (stateTicks > 400) {
                    setState(canManipulate && phase >= 2 ? State.MANIPULANDO : State.DESAPARECENDO);
                }
            }
            case MANIPULANDO -> {
                this.getNavigation().stop();
                if (stateTicks % 25 == 0) manipulate(sw, target);
                if (stateTicks > 100) setState(State.DESAPARECENDO);
            }
            case PERSEGUINDO -> {
                this.lookAtEntity(target, 60f, 60f);
                if (stateTicks % 10 == 0) this.getNavigation().startMovingTo(target, 1.15);
                if (stateTicks % 20 == 0) {
                    if (this.getPos().squaredDistanceTo(lastCheckPos) < 0.25) stuckChecks++; else stuckChecks = 0;
                    lastCheckPos = this.getPos();
                    if (stuckChecks >= 3) setState(State.DESAPARECENDO);
                }
                if (dist < 2.2) {
                    // Não é um chefe: o contato desorienta e ele some.
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 100, 0));
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
                    playAt(sw, target.getBlockPos(), SoundEvents.AMBIENT_CAVE.value(), 1.0f, 0.5f);
                    setState(State.DESAPARECENDO);
                } else if (stateTicks > 400) setState(State.DESAPARECENDO);
            }
            case DESAPARECENDO -> {
                this.getNavigation().stop();
                if (stateTicks == 1) puff(sw, 30);
                if (stateTicks >= 20) vanishNow(sw);
            }
        }
    }

    private static final SoundEvent[] NOISES = {
            SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, SoundEvents.BLOCK_GRAVEL_STEP,
            SoundEvents.BLOCK_WOOD_STEP, SoundEvents.BLOCK_CHEST_CLOSE
    };

    private void manipulate(ServerWorld sw, PlayerEntity target) {
        // Sons posicionais de origem desconhecida perto do jogador (placeholders de vanilla).
        BlockPos at = target.getBlockPos().add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
        SoundEvent se = random.nextInt(3) == 0 ? SoundEvents.AMBIENT_CAVE.value() : NOISES[random.nextInt(NOISES.length)];
        playAt(sw, at, se, 0.8f, 0.7f + random.nextFloat() * 0.4f);
        if (!Viajante0Config.INSTANCE.reduceVisualEffects) {
            sw.spawnParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + 1, target.getZ(),
                    12, 1.5, 1.0, 1.5, 0.05);
        }
    }

    private void playAt(ServerWorld sw, BlockPos pos, SoundEvent ev, float vol, float pitch) {
        sw.playSound(null, pos, ev, SoundCategory.AMBIENT, (float) (vol * Viajante0Config.INSTANCE.soundVolume), pitch);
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
