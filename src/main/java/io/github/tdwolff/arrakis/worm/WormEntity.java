package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.ArrakisConfig;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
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

    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int RISE_TICKS = 40;
    /** Ticks for the head to rear up and the mouth to open, and to shut again. */
    private static final int OPEN_TICKS = 12;
    private static final int SHUT_TICKS = 15;
    /** A charge covers this many widths, enough to run down a sprinting player. Then the worm gives up and dives. */
    private static final double CHARGE_LENGTH = 3.5;
    /** After a catch it carries on this far before going under. */
    private static final double FOLLOW_THROUGH = 0.8;
    /** Half the width of the open mouth, in widths. */
    private static final double MOUTH = 0.42;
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

    /** How close the worm comes before it charges, in widths. */
    public static final double STRIKE = 1.6;

    private Player target;
    private Vec3 heardAt;
    private int divingFor;
    private Boolean fromBelow;
    /** Ticks until a worm that has gone under reaches its prey. */
    private int tunnelling;
    private float chargeYaw;
    private double charged;

    /** Client only: where the worm has been, newest first. The body lies along it. */
    public final Deque<Vec3> path = new ArrayDeque<>();
    private float strength;
    private float lastStrength;
    private float opening;
    private float lastOpening;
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
        builder.define(CHARGING, false);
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

    public boolean isCharging() {
        return entityData.get(CHARGING);
    }

    /** How far the head is reared up with its mouth open, from 0 to 1. */
    public float opening(float partialTick) {
        return Mth.lerp(partialTick, lastOpening, opening);
    }

    /** Settles how this worm will strike. Left alone, it charges most of the time and rarely comes from below. */
    public void strikeFromBelow(boolean below) {
        fromBelow = below;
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
            tunnelTick((ServerLevel) level());
            if (++divingFor > age().diveTicks) {
                discard();
            }
        } else if (isCharging()) {
            chargeTick((ServerLevel) level());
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
        if (fromBelow == null) {
            fromBelow = random.nextDouble() < ArrakisConfig.FROM_BELOW_CHANCE.get();
        }
        // Measured from the nose, which is where it goes under.
        if (fromBelow && way.horizontalDistance() < age.tunnel + NOSE * age.width) {
            if (SinkholeEntity.hasRoom((ServerLevel) level(), heardAt, age)) {
                silenceTarget();
                tunnelling = tunnelTicks(age);
                dive();
                return;
            }
            fromBelow = false;
        }
        // A large worm would charge from further off than it goes under, so one that means to come from below must hold back.
        if (!fromBelow && way.horizontalDistance() < age.width * STRIKE) {
            silenceTarget();
            charge((ServerLevel) level(), way);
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

    private void silenceTarget() {
        if (target != null) {
            target.getData(ArrakisAttachments.WORM_NOISE).silence();
        }
    }

    /**
     * How long a worm stays unseen before the ground trembles: long enough to cover the distance, and for its tail to be
     * well under before the sand opens beneath its prey.
     */
    public static int tunnelTicks(WormAge age) {
        return Math.max((int) (age.tunnel / age.chargeSpeed), age.diveTicks + 10 - SinkholeShape.of(age).escape());
    }

    /** Follows its prey unseen after going under, then opens the sand beneath the last place it heard them. */
    private void tunnelTick(ServerLevel level) {
        if (tunnelling == 0) {
            return;
        }
        if (target != null && target.isAlive() && target.level() == level) {
            Vec3 heard = target.getData(ArrakisAttachments.WORM_NOISE).heardAt;
            heardAt = heard != null ? heard : heardAt;
        }
        if (--tunnelling == 0) {
            SinkholeEntity.open(level, heardAt, age());
        }
    }

    /** Rears up and runs its prey down with its mouth open. */
    private void charge(ServerLevel level, Vec3 way) {
        // It aims once. Prey that runs to the side can still get out of the way.
        chargeYaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        entityData.set(CHARGING, true);
        float pitch = age() == WormAge.GRANDFATHER ? 0.8F : age() == WormAge.ADULT ? 1.25F : 1.5F;
        level.playSound(null, getX(), getY(), getZ(), ArrakisEntities.WORM_SINKHOLE.get(), SoundSource.HOSTILE,
                Math.max(3, age().width / 5F), pitch);
    }

    private void chargeTick(ServerLevel level) {
        WormAge age = age();
        setYRot(Mth.approachDegrees(getYRot(), chargeYaw, (float) age.turn * 2));
        Vec3 ahead = direction(getYRot());
        Vec3 next = position().add(ahead.scale(age.chargeSpeed));
        charged += age.chargeSpeed / age.width;
        if (charged > CHARGE_LENGTH || !WormTerrain.isOpenSand(level, next, ahead, age)) {
            dive();
            return;
        }
        setPos(next.x, WormTerrain.height(level, next.x, next.z), next.z);
        eatAhead(level, age, ahead);
    }

    /** Swallows whatever is inside the open mouth, and breaks builds that it runs into. */
    private void eatAhead(ServerLevel level, WormAge age, Vec3 ahead) {
        double width = age.width;
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            for (double across = -MOUTH * width; across <= MOUTH * width; across++) {
                Vec3 at = position().add(ahead.scale(NOSE * width)).add(side.scale(across));
                SinkholeEntity.breakBuilds(level, Mth.floor(at.x), Mth.floor(at.z));
            }
        }
        for (Entity entity : level.getEntities(this, getBoundingBox().inflate(width), SinkholeEntity::canBeTaken)) {
            Vec3 way = entity.position().subtract(position());
            double forward = way.dot(ahead);
            if (forward > -0.5 * width && forward < 0.35 * width && Math.abs(way.dot(side)) < MOUTH * width
                    && way.y > -0.35 * width && way.y < 0.6 * width) {
                SinkholeEntity.swallow(level, entity);
                if (entity instanceof Player) {
                    charged = Math.max(charged, CHARGE_LENGTH - FOLLOW_THROUGH);
                }
            }
        }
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
        lastOpening = opening;
        opening = Mth.clamp(opening + (isCharging() && !isDiving() ? 1F / OPEN_TICKS : -1F / SHUT_TICKS), 0, 1);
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
        int count = Mth.ceil(strength * (2 + width * 0.35) * (1 + opening));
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
