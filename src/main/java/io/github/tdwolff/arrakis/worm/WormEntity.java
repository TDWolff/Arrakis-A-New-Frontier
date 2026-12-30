package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;

/** A worm travelling under the sand towards the last place it heard someone. Nothing can hurt it. */
public class WormEntity extends Entity {
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DIVING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int RISE_TICKS = 40;
    private static final int DIVE_TICKS = 60;
    private static final int GIVE_UP_TICKS = 20 * 120;
    private static final double[] STEERING = {0, 15, -15, 30, -30, 50, -50, 75, -75, 100, -100};

    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.86F, 0.68F, 0.42F), 4);

    /** Lengths are in worm widths. Points along the path are this far apart. */
    private static final double PATH_STEP = 0.1;
    public static final double WAKE_LENGTH = 2.8;
    public static final double BODY_LENGTH = 8;

    private Player target;
    private Vec3 heardAt;
    private int divingFor;

    /** Client only: where the worm has been, newest first. The body lies along it. */
    public final Deque<Vec3> path = new ArrayDeque<>();
    private float strength;
    private float lastStrength;

    public WormEntity(EntityType<? extends WormEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AGE, WormAge.JUVENILE.ordinal());
        builder.define(DIVING, false);
    }

    public WormAge age() {
        return WormAge.BY_ID.apply(entityData.get(AGE));
    }

    public void setAge(WormAge age) {
        entityData.set(AGE, age.ordinal());
    }

    public boolean isDiving() {
        return entityData.get(DIVING);
    }

    /** How far the wave has risen, from 0 to 1. */
    public float strength(float partialTick) {
        return Mth.lerp(partialTick, lastStrength, strength);
    }

    public void hunt(Player player) {
        target = player;
        headFor(player.position());
    }

    public void headFor(Vec3 place) {
        heardAt = place;
        Vec3 way = place.subtract(position());
        setYRot((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
    }

    /** Makes the worm go where it was sent, whatever it hears. */
    void stopListening() {
        target = null;
    }

    private void dive() {
        entityData.set(DIVING, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
        } else if (isDiving()) {
            if (++divingFor > DIVE_TICKS) {
                discard();
            }
        } else {
            huntTick();
        }
    }

    private void huntTick() {
        if (target != null) {
            WormNoise noise = target.getData(ArrakisAttachments.WORM_NOISE);
            if (!noise.heard() || !target.isAlive() || target.isRemoved() || target.level() != level()) {
                dive();
                return;
            }
            if (noise.heardAt != null) {
                heardAt = noise.heardAt;
            }
        }
        if (heardAt == null || tickCount > GIVE_UP_TICKS) {
            dive();
            return;
        }
        WormAge age = age();
        Vec3 way = heardAt.subtract(position());
        if (way.horizontalDistance() < age.width * 0.75) {
            // The sinkhole will open here. Until it exists, the worm passes underneath and loses interest.
            if (target != null) {
                target.getData(ArrakisAttachments.WORM_NOISE).silence();
            }
            dive();
            return;
        }

        double wanted = Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG;
        for (double detour : STEERING) {
            if (isSandAlong(wanted + detour, age.width)) {
                wanted += detour;
                break;
            }
        }
        setYRot(Mth.approachDegrees(getYRot(), (float) wanted, (float) age.turn));
        Vec3 next = position().add(direction(getYRot()).scale(age.speed));
        if (!WormTerrain.isOpenSand(level(), next, direction(getYRot()), age)) {
            dive();
            return;
        }
        setPos(next.x, WormTerrain.height(level(), next.x, next.z), next.z);
    }

    private boolean isSandAlong(double heading, double distance) {
        Vec3 direction = direction(heading);
        for (int step = 1; step <= 3; step++) {
            if (!WormTerrain.isOpenSand(level(), position().add(direction.scale(distance * step / 3)), direction, age())) {
                return false;
            }
        }
        return true;
    }

    private static Vec3 direction(double yaw) {
        return new Vec3(-Math.sin(yaw * Mth.DEG_TO_RAD), 0, Math.cos(yaw * Mth.DEG_TO_RAD));
    }

    private void clientTick() {
        lastStrength = strength;
        strength = Mth.clamp(strength + (isDiving() ? -1F / DIVE_TICKS : 1F / RISE_TICKS), 0, 1);
        double width = age().width;
        if (path.isEmpty()) {
            layPathBehind(width);
        } else if (path.peekFirst().subtract(position()).horizontalDistance() > width * PATH_STEP) {
            path.addFirst(position());
            if (path.size() > BODY_LENGTH / PATH_STEP + 2) {
                path.removeLast();
            }
        }
        spray(width);
    }

    /** A worm surfaces with its body already stretched out behind it, as far back as the sand allows. */
    private void layPathBehind(double width) {
        Vec3 ahead = direction(getYRot());
        for (double back = 0; back <= BODY_LENGTH; back += PATH_STEP) {
            Vec3 point = position().subtract(ahead.scale(back * width));
            if (back > 0 && !WormTerrain.isOpenSand(level(), point, ahead, age())) {
                break;
            }
            path.addLast(point);
        }
    }

    /** Sand boiling over the crest, and dust that hangs along both arms of the wake. */
    private void spray(double width) {
        var sand = new BlockParticleOption(ParticleTypes.BLOCK, ArrakisBlocks.DUNE_SAND.get().defaultBlockState());
        Vec3 ahead = direction(getYRot());
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        int count = Mth.ceil(strength * (2 + width * 0.35));
        for (int i = 0; i < count; i++) {
            double across = random.nextGaussian() * width * 0.25;
            Vec3 at = position().add(side.scale(across)).add(ahead.scale(width * (0.4 - random.nextDouble() * 0.8)));
            double y = WormTerrain.height(level(), at.x, at.z) + width * 0.22 * strength;
            level().addParticle(sand, true, at.x, y, at.z, random.nextGaussian() * 0.1, 0.15 + width * 0.01, random.nextGaussian() * 0.1);
        }
        for (int i = 0; i < Mth.ceil(count * 0.5); i++) {
            double back = random.nextDouble() * 1.6;
            double across = (random.nextBoolean() ? 1 : -1) * width * (0.35 + back * 0.45);
            Vec3 at = position().add(ahead.scale(-back * width)).add(side.scale(across));
            double y = WormTerrain.height(level(), at.x, at.z) + random.nextDouble() * width * 0.25;
            level().addParticle(DUST, true, at.x, y, at.z, 0, 0.02, 0);
            // The haze reads its size from the first speed value.
            level().addParticle(ArrakisEntities.SAND_HAZE.get(), true, at.x, y, at.z, 0.6 + width * 0.09, 0, 0);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(age().width * (BODY_LENGTH + 0.5));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public void kill() {
        dive();
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    /** Worms are never saved: see the entity type. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
