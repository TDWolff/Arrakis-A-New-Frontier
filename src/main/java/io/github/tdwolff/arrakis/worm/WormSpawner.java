package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Sends a worm after a player who has been heard. */
public final class WormSpawner {
    private static final double DISTANCE = 90;
    /** The grandfather needs a longer run-up, or it would surface almost on top of the player. */
    private static final double GRANDFATHER_DISTANCE = 140;
    /** A worm this close is already the answer to the noise. */
    private static final double SHARED = 200;
    /** Directions to look in, evenly spread, and how much closer to look if the first distance has no room. */
    private static final int DIRECTIONS = 32;
    private static final double[] CLOSER = {1, 0.85, 0.7};
    private static final int RETRY_TICKS = 20;

    private WormSpawner() {}

    static void onHeard(ServerLevel level, Player player) {
        if (player.tickCount % RETRY_TICKS != 0) {
            return;
        }
        float remoteness = remoteness(level, player.position());
        boolean grandfatherAllowed = remoteness >= 1;
        for (WormEntity worm : level.getEntities(ArrakisEntities.WORM.get(), worm -> true)) {
            if (worm.distanceToSqr(player) < SHARED * SHARED) {
                return;
            }
            grandfatherAllowed &= worm.age() != WormAge.GRANDFATHER;
        }
        if (!level.getEntities(ArrakisEntities.SINKHOLE.get(), hole -> hole.distanceToSqr(player) < SHARED * SHARED).isEmpty()) {
            return;
        }
        summon(level, player, WormAge.pick(level.random, remoteness, grandfatherAllowed));
    }

    /** How far out a place is: 0 at the world spawn, 1 in the deep desert, the only place the grandfather comes. */
    public static float remoteness(ServerLevel level, Vec3 position) {
        Vec3 spawn = level.getSharedSpawnPos().getCenter();
        double deep = Math.max(1, ArrakisConfig.DEEP_DESERT_DISTANCE.get());
        return (float) Math.min(1, position.subtract(spawn).horizontalDistance() / deep);
    }

    /** Brings up a worm on open sand around the player. Returns null if there is no room for one. */
    public static WormEntity summon(ServerLevel level, Player player, WormAge age) {
        double distance = age == WormAge.GRANDFATHER ? GRANDFATHER_DISTANCE : DISTANCE;
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < DIRECTIONS * CLOSER.length; i++) {
            // Steps by a number that shares no factor with the total, so neighbouring tries point different ways.
            double angle = start + i * 11 * Math.PI * 2 / DIRECTIONS;
            Vec3 direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 place = player.position().add(direction.scale(distance * CLOSER[i / DIRECTIONS]));
            if (WormTerrain.isOpenSand(level, place, direction, age)) {
                WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
                worm.setAge(age);
                worm.setPos(place.x, WormTerrain.height(level, place.x, place.z), place.z);
                worm.hunt(player);
                level.addFreshEntity(worm);
                return worm;
            }
        }
        return null;
    }
}
