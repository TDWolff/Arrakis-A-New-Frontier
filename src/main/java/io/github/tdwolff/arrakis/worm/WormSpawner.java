package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/** Sends a worm after a player who has been heard, or to a thumper. */
public final class WormSpawner {
    private static final double DISTANCE = 120;
    /** The grandfather needs a longer run-up, or it would surface almost on top of the player. */
    private static final double GRANDFATHER_DISTANCE = 170;
    /** A worm this close is already the answer to the noise. */
    private static final double SHARED = 200;
    /** Directions to look in, evenly spread, and how much closer to look if the first distance has no room. */
    private static final int DIRECTIONS = 32;
    private static final double[] CLOSER = {1, 0.85, 0.7};
    private static final int RETRY_TICKS = 20;

    /** The only places the grandfather comes. */
    public static final TagKey<Biome> DEEP_DESERT = TagKey.create(Registries.BIOME, Arrakis.id("deep_desert"));

    private WormSpawner() {}

    /** How far from its prey a worm first comes up. */
    static double distance(WormAge age) {
        return age == WormAge.GRANDFATHER ? GRANDFATHER_DISTANCE : DISTANCE;
    }

    static void onHeard(ServerLevel level, Player player) {
        if (player.tickCount % RETRY_TICKS != 0) {
            return;
        }
        WormEntity worm = nearestWorm(level, player.position());
        if (worm != null) {
            worm.notice(player);
        } else {
            WormNoise noise = player.getData(ArrakisAttachments.WORM_NOISE);
            WormEntity called = null;
            if (noise.isDrawn()) {
                if (!level.getEntities(ArrakisEntities.WORM.get(), passing -> passing.distanceToSqr(player) < SHARED * SHARED).isEmpty()) {
                    // The one that noticed them is still on its way under. It comes back up once it is gone.
                    return;
                }
                called = summon(level, player.position(), noise.drawn(), noise.drawnFrom());
            }
            if (called == null) {
                called = call(level, player.position(), false);
            }
            if (called != null) {
                called.hunt(player);
            }
        }
    }

    /** Every worm in earshot hears a thump. If there are none and it has gone on for long enough, one is called. */
    static void onThump(ServerLevel level, BlockPos thumper, boolean callsWorm) {
        Vec3 place = Vec3.atBottomCenterOf(thumper);
        boolean heard = false;
        for (WormEntity worm : level.getEntities(ArrakisEntities.WORM.get(), worm -> !worm.isPassing() && worm.distanceToSqr(place) < SHARED * SHARED)) {
            worm.hearThump(thumper);
            heard = true;
        }
        if (callsWorm && !heard) {
            WormEntity called = call(level, place, true);
            if (called != null) {
                called.hearThump(thumper);
            }
        }
    }

    /** The nearest worm that is out to feed. */
    static WormEntity nearestWorm(ServerLevel level, Vec3 place) {
        return level.getEntities(ArrakisEntities.WORM.get(), worm -> (!worm.isPassing() || worm.isReturning()) && worm.distanceToSqr(place) < SHARED * SHARED).stream()
                .min(Comparator.comparingDouble(worm -> worm.distanceToSqr(place))).orElse(null);
    }

    /**
     * Brings a worm of a random age to a place, unless one is feeding nearby. A thumper brings older worms the further it
     * stands from rock, and the grandfather only on wide open sand.
     */
    private static WormEntity call(ServerLevel level, Vec3 place, boolean byThumper) {
        if (!level.getEntities(ArrakisEntities.SINKHOLE.get(), hole -> hole.distanceToSqr(place) < SHARED * SHARED).isEmpty()) {
            return null;
        }
        float remoteness = remoteness(level, place);
        float lure = byThumper ? WormTerrain.openness(level, place) : 0;
        boolean grandfatherAllowed = level.getBiome(BlockPos.containing(place)).is(DEEP_DESERT) && (!byThumper || lure >= 1)
                && level.getEntities(ArrakisEntities.WORM.get(), worm -> worm.age() == WormAge.GRANDFATHER).isEmpty();
        return summon(level, place, WormAge.pick(level.random, remoteness, grandfatherAllowed, lure));
    }

    /** How far out a place is: 0 at the world spawn, 1 where adults are as common as they get. */
    public static float remoteness(ServerLevel level, Vec3 position) {
        Vec3 spawn = level.getSharedSpawnPos().getCenter();
        double deep = Math.max(1, ArrakisConfig.DEEP_DESERT_DISTANCE.get());
        return (float) Math.min(1, position.subtract(spawn).horizontalDistance() / deep);
    }

    /** Brings up a worm on open sand around a place and heads it there. Returns null if there is no room for one. */
    public static WormEntity summon(ServerLevel level, Vec3 goal, WormAge age) {
        return summon(level, goal, age, null);
    }

    /** @param from where it should come from if there is room, or null for anywhere */
    private static WormEntity summon(ServerLevel level, Vec3 goal, WormAge age, Vec3 from) {
        double distance = distance(age);
        double start = from == null ? level.random.nextDouble() * Math.PI * 2 : Math.atan2(from.z - goal.z, from.x - goal.x);
        for (int i = 0; i < DIRECTIONS * CLOSER.length; i++) {
            // Steps by a number that shares no factor with the total, so neighbouring tries point different ways.
            double angle = start + i * 11 * Math.PI * 2 / DIRECTIONS;
            Vec3 direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 place = goal.add(direction.scale(distance * CLOSER[i / DIRECTIONS]));
            // Land that is loaded but standing still would leave it frozen there.
            if (level.isPositionEntityTicking(BlockPos.containing(place)) && WormTerrain.isOpenSand(level, place, direction, age)) {
                WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
                worm.setAge(age);
                worm.setPos(place.x, WormTerrain.height(level, place.x, place.z), place.z);
                worm.headFor(goal);
                level.addFreshEntity(worm);
                return worm;
            }
        }
        return null;
    }
}
