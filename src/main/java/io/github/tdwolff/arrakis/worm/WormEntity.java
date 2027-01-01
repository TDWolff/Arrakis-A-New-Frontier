package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.BlockPos;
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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** A worm travelling under the sand towards the last place it heard someone, or a thumper. Nothing can hurt it. */
public class WormEntity extends Entity {
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DIVING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    /** Coming for its prey with its mouth already open, but not charging yet. */
    private static final EntityDataAccessor<Boolean> GAPING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PASSING = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    /** How many ticks ago it burst out of the sand before a charge, or 0 if it is not doing that. See {@link WormBreach}. */
    private static final EntityDataAccessor<Integer> BREACH = SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.INT);

    private static final int RISE_TICKS = 40;
    /** Ticks for the mouth to open, and to shut again. */
    private static final int OPEN_TICKS = 24;
    private static final int SHUT_TICKS = 15;
    /** How much of the way to its prey a charging worm spends rising out of the sand. */
    private static final double RISE_SHARE = 0.7;
    /** A charge covers this many widths, enough to run down a sprinting player. Then the worm gives up and dives. */
    private static final double CHARGE_LENGTH = 3.5;
    /** After a catch it carries on this far before going under. */
    private static final double FOLLOW_THROUGH = 0.8;
    /** Half the width of the open mouth, in widths. */
    private static final double MOUTH = 0.42;
    /** How far the top of the mouth stands above the sand once it has risen. */
    private static final double MOUTH_TOP = 0.75;
    /** How far above it a charging worm looks for prey standing on a thin dune, in blocks. */
    private static final int HIGHEST_PERCH = 64;
    private static final int GIVE_UP_TICKS = 20 * 120;
    /** A passing worm is this many times faster than one that is hunting, and goes under after this many blocks. */
    private static final double PASSING_SPEED = 2.1;
    private static final double PASSING_LENGTH = 280;
    /** It starts to bend away from people this many blocks before they are too close. */
    private static final double SHY = 20;
    /** A passing worm is in a hurry, and goes under this many times quicker. */
    private static final double PASSING_DIVE = 1.6;
    /** After a breach it comes up again no closer than this many blocks from where it would strike. */
    private static final double HEAD_START = 40;
    /** How many blocks apart it checks the way while it backs off. */
    private static final double BACK_STEP = 4;
    /** Degrees it turns in a tick while it stands upright. */
    private static final float LOOK_AROUND = 4;
    private static final double[] STEERING = {0, 15, -15, 30, -30, 50, -50, 75, -75, 100, -100};

    /** Lengths are in worm widths. Points along the path are this far apart. */
    private static final double PATH_STEP = WormTerrain.RIDE_STEP;
    public static final double BODY_LENGTH = 8;
    /** How far the nose reaches ahead of the worm's position. A diving worm goes under here. */
    public static final double NOSE = 0.45;
    /** How far a diving worm travels, enough to bring the tail under too. */
    private static final double DIVE_LENGTH = BODY_LENGTH + NOSE + 1.5;

    /** How close the worm comes before it charges, in widths. */
    public static final double STRIKE = 1.6;

    /** How close it comes before it opens its mouth, in widths, and never less than this many blocks. */
    private static final double GAPE = 4;
    private static final int GAPE_BLOCKS = 40;
    /** How far it rises while it only shows its mouth. It does the rest while charging. */
    private static final float GAPING_RISE = 0.5F;

    /** A thumper that has made no sound for this long has stopped. */
    private static final int THUMP_MEMORY = ThumperBlockEntity.BEAT + 10;

    private Player target;
    /** The nearest thumper it hears, and when that last thumped. */
    private BlockPos thumper;
    private long thumpedAt;
    /** Whether it is after the thumper rather than its target. */
    private boolean afterThumper;
    private boolean deaf;
    private Vec3 heardAt;
    private int divingFor;
    private Boolean fromBelow;
    /** Ticks until a worm that has gone under reaches its prey. */
    private int tunnelling;
    private float chargeYaw;
    private double charged;
    /** Where a passing worm is heading, and how far it has come. */
    private double passingYaw;
    private double passed;
    /** Whether it has shown itself before its charge. */
    private boolean breached;
    /** Whether its prey got away while it did. */
    private boolean lostPrey;
    /** Whether a passing worm has only gone under to come back and hunt. */
    private boolean returning;
    /** Client only: the breach, drawn smoothly. */
    private int breach;

    /** Client only: where the worm has been, newest first. The body lies along it. */
    public final Deque<Vec3> path = new ArrayDeque<>();
    private float strength;
    private float lastStrength;
    private float opening;
    private float lastOpening;
    private float risen;
    private float lastRisen;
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
        builder.define(GAPING, false);
        builder.define(PASSING, false);
        builder.define(BREACH, 0);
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

    /** Whether its mouth is open, or opening. */
    public boolean isGaping() {
        return !isDiving() && (isCharging() || entityData.get(GAPING));
    }

    public boolean isCharging() {
        return entityData.get(CHARGING);
    }

    /** Whether it is only on its way somewhere, and leaves everyone alone. */
    public boolean isPassing() {
        return entityData.get(PASSING);
    }

    /** Blocks per tick while it is not charging. */
    private double speed() {
        return age().speed * (isPassing() ? PASSING_SPEED : 1);
    }

    /** How far the head is reared up with its mouth open, from 0 to 1. */
    public float opening(float partialTick) {
        return Mth.lerp(partialTick, lastOpening, opening);
    }

    /** How far it has risen out of the sand to charge, from 0 to 1. This takes longer than opening the mouth. */
    public float risen(float partialTick) {
        return Mth.lerp(partialTick, lastRisen, risen);
    }

    /** Settles how this worm will strike. Left alone, it charges most of the time and rarely comes from below. */
    public void strikeFromBelow(boolean below) {
        fromBelow = below && age().comesFromBelow;
    }

    /** How much dust the worm throws up as it surfaces, from 0 to 1. */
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
        double time = Math.min(divingFor + partialTick, diveTicks());
        double startSpeed = speed() / age.width;
        double acceleration = 2 * (DIVE_LENGTH - startSpeed * diveTicks()) / Mth.square((double) diveTicks());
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

    public void hunt(Player player) {
        target = player;
        headFor(player.position());
    }

    public void headFor(Vec3 place) {
        heardAt = place;
        Vec3 way = place.subtract(position());
        setYRot((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
    }

    /** Makes the worm race past a place and on into the distance. */
    public void passBy(Vec3 place) {
        stopListening();
        headFor(place);
        passingYaw = getYRot();
        entityData.set(PASSING, true);
    }

    /** Makes a passing worm hunt a player after all. */
    public void turnOn(Player player) {
        returning = true;
        target = player;
        heardAt = player.position();
        dive();
    }

    public boolean isReturning() {
        return returning;
    }

    /** It has gone under, and now hunts like any other worm. */
    private void comeBack() {
        returning = false;
        deaf = false;
        divingFor = 0;
        entityData.set(PASSING, false);
        entityData.set(DIVING, false);
        // Anyone who has seen it pass has earned the warning.
        fromBelow = false;
        backOff((ServerLevel) level());
        startBreach();
    }

    /** One that was passing close by moves away unseen first, if it can, so that its prey gets a fair start. */
    private void backOff(ServerLevel level) {
        Vec3 away = position().subtract(heardAt).multiply(1, 0, 1);
        double distance = WormSpawner.distance(age());
        if (away.lengthSqr() < 1 || away.length() >= distance) {
            return;
        }
        Vec3 out = away.normalize();
        // Only as far as it can come straight back from. Rock in between would cut it off from its prey.
        Vec3 place = null;
        for (double back = away.length() + BACK_STEP; back <= distance; back += BACK_STEP) {
            Vec3 further = heardAt.add(out.scale(back));
            if (!level.isPositionEntityTicking(BlockPos.containing(further)) || !WormTerrain.isOpenSand(level, further, out, age())) {
                break;
            }
            place = further;
        }
        if (place != null) {
            ride(place, out);
        }
    }

    /** How many ticks ago it burst out of the sand, or less than 0 if it is not breaching. */
    public float breach(float partialTick) {
        return breach == 0 ? -1 : breach - 1 + partialTick;
    }

    public boolean isBreaching() {
        return entityData.get(BREACH) > 0;
    }

    private int diveTicks() {
        return isPassing() ? (int) (age().diveTicks / PASSING_DIVE) : age().diveTicks;
    }

    /** Sends a passing worm under at once. */
    public void scare() {
        if (!isDiving()) {
            dive();
        }
    }

    /** Makes the worm go where it was sent, whatever it hears. */
    void stopListening() {
        target = null;
        deaf = true;
    }

    public void hearThump(BlockPos place) {
        if (!deaf && (thumper == null || place.distToCenterSqr(position()) <= thumper.distToCenterSqr(position()))) {
            thumper = place;
            thumpedAt = level().getGameTime();
        }
    }

    /** A worm drawn by a thumper also hears players, and turns on one who is louder. */
    public void notice(Player player) {
        if (!deaf && target == null && thumper != null) {
            target = player;
        }
    }

    public boolean isAfterThumper() {
        return afterThumper;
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
            if (++divingFor > diveTicks()) {
                if (returning) {
                    comeBack();
                } else {
                    discard();
                }
            }
        } else if (isCharging()) {
            chargeTick((ServerLevel) level());
        } else if (isBreaching()) {
            breachTick((ServerLevel) level());
        } else if (isPassing()) {
            passTick();
        } else {
            huntTick();
        }
    }

    private void passTick() {
        double clearance = PassingWorms.clearance(age());
        double wanted = passingYaw;
        for (Player player : level().players()) {
            Vec3 way = player.position().subtract(position());
            double distance = way.horizontalDistance();
            if (player.isSpectator() || distance > clearance + SHY) {
                continue;
            }
            if (distance < clearance) {
                dive();
                return;
            }
            Vec3 ahead = direction(getYRot());
            if (way.dot(ahead) > 0) {
                // Away from whichever side they are on.
                wanted = getYRot() + (way.x * -ahead.z + way.z * ahead.x > 0 ? -45 : 45);
            }
        }
        passed += speed();
        if (passed > PASSING_LENGTH) {
            dive();
            return;
        }
        advance(wanted);
    }

    private void startBreach() {
        breached = true;
        entityData.set(BREACH, 1);
    }

    /** Everyone can see it and nobody is in danger yet. It watches its prey, and then goes after it unseen. */
    private void breachTick(ServerLevel level) {
        lostPrey |= !listen();
        WormBreach shape = WormBreach.of(age());
        int time = entityData.get(BREACH) + 1;
        Vec3 way = heardAt.subtract(position());
        if (time < shape.topples()) {
            setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG), LOOK_AROUND));
        } else if (time == shape.gone() + 1) {
            if (lostPrey) {
                discard();
                return;
            }
            comeUpCloser(level, shape, way.horizontalDistance());
        }
        entityData.set(BREACH, time > shape.end() ? 0 : time);
    }

    /** Moves to where the head went in, or less far if that is too close to its prey. */
    private void comeUpCloser(ServerLevel level, WormBreach shape, double distance) {
        WormAge age = age();
        double forward = Math.min(shape.landing() * age.width, distance - age.width * STRIKE - HEAD_START);
        Vec3 ahead = direction(getYRot());
        Vec3 next = position().add(ahead.scale(forward));
        if (forward > 0 && WormTerrain.isOpenSand(level, next, ahead, age)) {
            ride(next, ahead);
        }
    }

    private void huntTick() {
        if (!listen() || heardAt == null || tickCount > GIVE_UP_TICKS) {
            dive();
            return;
        }
        WormAge age = age();
        Vec3 way = heardAt.subtract(position());
        float heading = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        if (fromBelow == null) {
            fromBelow = age.comesFromBelow && random.nextDouble() < ArrakisConfig.FROM_BELOW_CHANCE.get();
        }
        // Measured from the nose, which is where it goes under.
        if (!fromBelow && !breached && way.horizontalDistance() > age.width * STRIKE) {
            startBreach();
            return;
        }
        if (fromBelow && way.horizontalDistance() < age.tunnel + NOSE * age.width) {
            if (SinkholeEntity.hasRoom((ServerLevel) level(), heardAt, age)) {
                silenceTarget();
                tunnelling = tunnelTicks(age);
                dive();
                return;
            }
            fromBelow = false;
        }
        if (!fromBelow && way.horizontalDistance() < age.width * STRIKE) {
            silenceTarget();
            charge((ServerLevel) level(), way);
            return;
        }

        if (!fromBelow) {
            // Prey sees it coming. One that gets well away again makes it shut its mouth.
            double near = Math.max(GAPE * age.width, GAPE_BLOCKS) * (isGaping() ? 1.25 : 1);
            entityData.set(GAPING, way.horizontalDistance() < near);
        }

        advance(heading);
    }

    /** Moves on towards a heading and around any rock in the way, or dives if there is no way around. */
    private void advance(double heading) {
        WormAge age = age();
        double wanted = heading;
        for (double detour : STEERING) {
            if (isSandAlong(wanted + detour, age.width)) {
                wanted += detour;
                break;
            }
        }
        setYRot(Mth.approachDegrees(getYRot(), (float) wanted, (float) age.turn));
        Vec3 next = position().add(direction(getYRot()).scale(speed()));
        if (!WormTerrain.isOpenSand(level(), next, direction(getYRot()), age)) {
            dive();
            return;
        }
        smashAhead((ServerLevel) level(), next, direction(getYRot()), false);
        ride(next, direction(getYRot()));
    }

    private void smashAhead(ServerLevel level, Vec3 next, Vec3 ahead, boolean mayBreakBuilds) {
        SmashedDunes.of(level).smash(level, next.add(ahead.scale(NOSE * age().width)), ahead, age(), mayBreakBuilds);
    }

    private void ride(Vec3 next, Vec3 ahead) {
        setPos(next.x, WormTerrain.rideHeight(level(), next, ahead, age().width), next.z);
    }

    /** Goes for whichever is louder, its target or a thumper. Returns false once it has lost them both. */
    private boolean listen() {
        boolean lost = false;
        if (thumper != null && level().getGameTime() - thumpedAt > THUMP_MEMORY) {
            thumper = null;
            lost = true;
        }
        if (target != null) {
            WormNoise noise = target.getData(ArrakisAttachments.WORM_NOISE);
            if (!noise.heard() || !target.isAlive() || target.isRemoved() || target.level() != level()) {
                target = null;
                lost = true;
            } else if (thumper == null || noise.loudness() > ArrakisConfig.THUMPER_NOISE.get()) {
                afterThumper = false;
                if (noise.heardAt != null) {
                    heardAt = noise.heardAt;
                }
                return true;
            }
        }
        afterThumper = thumper != null;
        if (afterThumper) {
            heardAt = Vec3.atBottomCenterOf(thumper);
        }
        return afterThumper || !lost;
    }

    /** Once it strikes, its target is off the hook until they make more noise. */
    private void silenceTarget() {
        if (target != null) {
            target.getData(ArrakisAttachments.WORM_NOISE).silence();
        }
        if (afterThumper) {
            target = null;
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
        smashAhead(level, next, ahead, level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING));
        ride(next, ahead);
        eatAhead(level, age, ahead);
    }

    /** Swallows whatever is inside the open mouth, and breaks builds that it runs into. */
    private void eatAhead(ServerLevel level, WormAge age, Vec3 ahead) {
        double width = age.width;
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        if (afterThumper) {
            Vec3 way = heardAt.subtract(position());
            if (way.dot(ahead) < NOSE * width && Math.abs(way.dot(side)) < MOUTH * width) {
                // Bait is always eaten, even where worms may not break builds.
                if (level.getBlockState(thumper).is(ArrakisBlocks.THUMPER)) {
                    level.destroyBlock(thumper, false);
                }
                afterThumper = false;
                charged = Math.max(charged, CHARGE_LENGTH - FOLLOW_THROUGH);
            }
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            for (double across = -MOUTH * width; across <= MOUTH * width; across++) {
                Vec3 at = position().add(ahead.scale(NOSE * width)).add(side.scale(across));
                SinkholeEntity.breakBuilds(level, Mth.floor(at.x), Mth.floor(at.z));
                breakOverhead(level, Mth.floor(at.x), Mth.floor(at.z));
            }
        }
        for (Entity entity : level.getEntities(this, getBoundingBox().inflate(width).expandTowards(0, HIGHEST_PERCH, 0), SinkholeEntity::canBeTaken)) {
            Vec3 way = entity.position().subtract(position());
            double forward = way.dot(ahead);
            if (forward > -0.5 * width && forward < 0.35 * width && Math.abs(way.dot(side)) < MOUTH * width
                    && way.y > -0.35 * width && (way.y < MOUTH_TOP * width || isPerched(level, entity))) {
                SinkholeEntity.swallow(level, entity);
                if (entity instanceof Player) {
                    charged = Math.max(charged, CHARGE_LENGTH - FOLLOW_THROUGH);
                }
            }
        }
    }

    /** Breaks whatever hangs over the sand low enough for the mouth to hit. Rock is left alone. */
    private void breakOverhead(ServerLevel level, int x, int z) {
        var pos = new BlockPos.MutableBlockPos(x, 0, z);
        int bottom = WormTerrain.ground(level, x, z);
        int top = Math.min(Mth.floor(getY() + MOUTH_TOP * age().width), WormTerrain.height(level, x, z));
        for (int y = bottom; y < top; y++) {
            var state = level.getBlockState(pos.setY(y));
            if (!state.isAir() && !state.is(WormHearing.WORM_PROOF) && !state.is(WormHearing.CARRIES_VIBRATIONS) && state.getDestroySpeed(level, pos) >= 0) {
                level.destroyBlock(pos, true);
            }
        }
    }

    /** Standing on top of a thin dune is no escape, unlike a walkway high above the sand. The worm goes through the dune and takes whatever comes down. */
    private static boolean isPerched(ServerLevel level, Entity entity) {
        return SmashedDunes.of(level).isOver(entity) || entity.getY() < SinkholeEntity.sandTop(level, entity.getBlockX(), entity.getBlockZ()) + 1.5;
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
        double width = age().width;
        if (breachClientTick(width)) {
            return;
        }
        lastStrength = strength;
        lastOpening = opening;
        opening = Mth.clamp(opening + (isGaping() ? 1F / OPEN_TICKS : -1F / SHUT_TICKS), 0, 1);
        lastRisen = risen;
        // Bigger worms take longer to reach their prey, and longer to rise.
        float riseTicks = (float) (STRIKE * width / age().chargeSpeed * RISE_SHARE);
        float wanted = !isGaping() ? 0 : isCharging() ? 1 : GAPING_RISE;
        risen = Mth.approach(risen, wanted, wanted < risen ? 1F / SHUT_TICKS : 1 / riseTicks);
        if (isDiving()) {
            lastSurfaced = surfaced;
            divingFor++;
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

    /** Returns whether it is breaching, in which case none of the travelling body shows. */
    private boolean breachClientTick(double width) {
        int sent = entityData.get(BREACH);
        if (sent == 0 && breach == 0) {
            return false;
        }
        // Counts along by itself, so that it moves smoothly however the messages arrive.
        breach = sent == 0 ? 0 : breach == 0 || Math.abs(sent - breach) > 5 ? sent : breach + 1;
        // Everything starts anew when it comes up to chase.
        path.clear();
        surfacedAt = null;
        surfaced = lastSurfaced = 0;
        divingFor = 0;
        opening = lastOpening = risen = lastRisen = 0;
        strength = lastStrength = 1;
        if (breach > 0) {
            new WormDust(level(), random, age(), 1).breach(position(), direction(getYRot()), WormBreach.of(age()), breach);
        }
        return breach > 0;
    }

    /** The body comes up from straight behind and below the place where the nose breaks the surface. */
    private void layPathBehind(double width) {
        Vec3 ahead = direction(getYRot());
        surfacedAt = position().add(ahead.scale(NOSE * width));
        for (double back = 0; back <= 2; back += PATH_STEP) {
            path.addLast(position().subtract(ahead.scale(back * width)));
        }
    }

    /** Dust all around the moving body. See {@link WormDust}. */
    private void spray(double width) {
        var dust = new WormDust(level(), random, age(), strength);
        Vec3 ahead = direction(getYRot());
        double travel = diveTravel(0);
        // The body shows from where it slides out of the sand to where it goes under again.
        double exit = Math.min(surfaced - NOSE, BODY_LENGTH - travel);
        dust.alongBody(position(), ahead, List.copyOf(path), travel - BODY_LENGTH, exit, opening, tickCount);
        if (opening > 0) {
            dust.aroundMouth(position(), ahead, opening, risen * risen * (3 - 2 * risen));
        }
        // A little ahead, because the sand at the nose itself is already gone.
        Vec3 nose = position().add(ahead.scale((NOSE + 0.12) * width + 1));
        if (!isDiving() && WormTerrain.height(level(), nose.x, nose.z) > getY() + width * 0.2) {
            // Bursting through a dune too thin to climb.
            dust.atHole(nose);
        }
        if (isDiving()) {
            dust.atHole(position().add(ahead.scale(NOSE * width)));
        }
        if (surfacedAt != null && surfaced + travel < BODY_LENGTH) {
            dust.atHole(surfacedAt);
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
