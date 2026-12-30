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
import net.minecraft.server.level.ServerLevel;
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
    private static final int GIVE_UP_TICKS = 20 * 120;
    private static final double[] STEERING = {0, 15, -15, 30, -30, 50, -50, 75, -75, 100, -100};

    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.86F, 0.68F, 0.42F), 4);

    /** Lengths are in worm widths. Points along the path are this far apart. */
    private static final double PATH_STEP = 0.1;
    public static final double WAKE_LENGTH = 2.8;
    public static final double BODY_LENGTH = 8;
    /** How far the nose reaches ahead of the worm's position. A diving worm goes under here. */
    public static final double NOSE = 0.45;
    /** How far a diving worm travels, enough to bring the tail under too. */
    private static final double DIVE_LENGTH = BODY_LENGTH + NOSE + 1.5;

    /** How close the worm comes before it goes under to feed, in widths. Outside the rim of the sinkhole. */
    public static final double STRIKE = 1.6;

    private Player target;
    private Vec3 heardAt;
    private int divingFor;

    /** Client only: where the worm has been, newest first. The body lies along it. */
    public final Deque<Vec3> path = new ArrayDeque<>();
    private float strength;
    private float lastStrength;
    /** Client only: how much open sand there is ahead of a diving worm, in widths. */
    private double sandAhead;
    /** Client only: where the worm came up, and how far it has moved since, in widths. */
    private Vec3 surfacedAt;
    private double surfaced;
    private double lastSurfaced;
    /** Client only: the newest place the server sent, applied during the tick so that movement is drawn smoothly. */
    private Vec3 sentPosition;
    private float sentYaw;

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

    /**
     * How far the body has moved forward since the dive began, in widths. The worm's position stays where it went
     * under, and the body streams past it into the ground, picking up speed.
     */
    public double diveTravel(float partialTick) {
        if (!isDiving()) {
            return 0;
        }
        WormAge age = age();
        double time = Math.min(divingFor + partialTick, age.diveTicks);
        double startSpeed = age.speed / age.width;
        double acceleration = 2 * (DIVE_LENGTH - startSpeed * age.diveTicks) / Mth.square((double) age.diveTicks);
        return startSpeed * time + acceleration * time * time / 2;
    }

    /** Whether any of the body is still above ground. */
    private boolean isGoingUnder() {
        return isDiving() && diveTravel(0) < BODY_LENGTH + NOSE;
    }

    /** How far the worm has moved since its nose broke the surface, in widths. The body slides out at that spot. */
    public double surfaceTravel(float partialTick) {
        return Mth.lerp(partialTick, lastSurfaced, surfaced);
    }

    /** How far the wave of a diving worm rolls on before it runs out of sand, in widths. */
    public double sandAhead() {
        return sandAhead;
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
            if (++divingFor > age().diveTicks) {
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
        if (way.horizontalDistance() < age.width * STRIKE) {
            // It goes under just short of its prey and comes up beneath them, mouth first.
            if (level() instanceof ServerLevel level) {
                SinkholeEntity.open(level, heardAt, age);
            }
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

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        sentPosition = new Vec3(x, y, z);
        sentYaw = yaw;
    }

    private void clientTick() {
        if (sentPosition != null) {
            setPos(sentPosition);
            setYRot(sentYaw);
            sentPosition = null;
        }
        lastStrength = strength;
        double width = age().width;
        if (isDiving()) {
            lastSurfaced = surfaced;
            if (divingFor++ == 0) {
                sandAhead = measureSandAhead(width);
            }
            if (isGoingUnder()) {
                spray(width);
            }
            return;
        }
        strength = Math.min(1, strength + 1F / RISE_TICKS);
        lastSurfaced = surfaced;
        surfaced += position().subtract(xo, yo, zo).horizontalDistance() / width;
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

    /** The body comes up from straight behind and below the place where the nose breaks the surface. */
    private void layPathBehind(double width) {
        Vec3 ahead = direction(getYRot());
        surfacedAt = position().add(ahead.scale(NOSE * width));
        for (double back = 0; back <= 2; back += PATH_STEP) {
            path.addLast(position().subtract(ahead.scale(back * width)));
        }
    }

    private double measureSandAhead(double width) {
        Vec3 ahead = direction(getYRot());
        double distance = 0;
        while (distance < 2 && WormTerrain.isOpenSand(level(), position().add(ahead.scale((distance + 0.9) * width)), ahead, age())) {
            distance += 0.25;
        }
        return distance;
    }

    /** Sand boiling over the crest, and dust that hangs along both arms of the wake. */
    private void spray(double width) {
        var sand = new BlockParticleOption(ParticleTypes.BLOCK, ArrakisBlocks.DUNE_SAND.get().defaultBlockState());
        Vec3 ahead = direction(getYRot());
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        int count = Mth.ceil(strength * (2 + width * 0.35));
        if (surfacedAt != null && surfaced + diveTravel(0) < BODY_LENGTH) {
            // Sand keeps boiling where the rest of the body is still sliding out.
            for (int i = 0; i < Mth.ceil(count * 0.5); i++) {
                double x = surfacedAt.x + random.nextGaussian() * width * 0.3;
                double z = surfacedAt.z + random.nextGaussian() * width * 0.3;
                double y = WormTerrain.height(level(), x, z) + 0.2;
                level().addParticle(sand, true, x, y, z, random.nextGaussian() * 0.1, 0.15 + width * 0.01, random.nextGaussian() * 0.1);
                level().addParticle(ArrakisEntities.SAND_HAZE.get(), true, x, y, z, 0.6 + width * 0.09, 0, 0);
            }
        }
        // A diving worm throws up sand where its body goes under.
        Vec3 centre = isDiving() ? position().add(ahead.scale(width * 0.6)) : position();
        for (int i = 0; i < count; i++) {
            double across = random.nextGaussian() * width * 0.25;
            Vec3 at = centre.add(side.scale(across)).add(ahead.scale(width * (0.4 - random.nextDouble() * 0.8)));
            double y = WormTerrain.height(level(), at.x, at.z) + width * 0.22 * strength;
            level().addParticle(sand, true, at.x, y, at.z, random.nextGaussian() * 0.1, 0.15 + width * 0.01, random.nextGaussian() * 0.1);
        }
        for (int i = 0; i < Mth.ceil(count * 0.5); i++) {
            double back = random.nextDouble() * (isDiving() ? 0.5 : 1.6);
            double across = (random.nextBoolean() ? 1 : -1) * width * (0.35 + back * 0.45);
            Vec3 at = centre.add(ahead.scale(-back * width)).add(side.scale(across));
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
