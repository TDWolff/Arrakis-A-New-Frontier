package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.wreck.NearestWrecks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Works out what a Mentat can recall from where they stand. It reads the shape of the world, so no land has to be loaded. */
public final class Recollection {
    /** Where the deep desert begins. See the deep_desert density function. */
    private static final int DEEP_DESERT = 2000;
    /** The rock mask above the first cliff. See the rock_height density function. */
    private static final double CLIFF = 0.3;
    /** Just above the flat sand, where every rock formation is at its widest. */
    private static final int FORMATION_HEIGHT = 66;
    private static final int MAX_ROCKS = 3;
    private static final int NEAREST = 24;
    private static final int FURTHEST = 1600;
    private static final int RING_STEP = 16;
    /** Rocks closer together than this, in degrees, are recalled as one. */
    private static final float APART = 35;

    private Recollection() {}

    public static List<MentalPlace> of(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 from = player.position();
        List<MentalPlace> places = new ArrayList<>();
        boolean arrakis = level.dimensionTypeRegistration().is(Characters.ASKS);
        if (arrakis) {
            var router = level.getChunkSource().randomState().router();
            places.addAll(rocks(router.continents(), router.veinGap(), from));
        }
        home(player).ifPresent(home -> places.add(place(MentalPlace.Kind.HOME, from, home)));
        collector(player).ifPresent(pos -> places.add(place(MentalPlace.Kind.COLLECTOR, from, pos)));
        double out = from.horizontalDistance();
        if (arrakis && out > 1) {
            boolean deep = out > DEEP_DESERT;
            Vec3 edge = from.multiply(1, 0, 1).scale(DEEP_DESERT / out);
            places.add(place(deep ? MentalPlace.Kind.EDGE : MentalPlace.Kind.DEEP_DESERT, from, edge));
        }
        if (arrakis) {
            NearestWrecks.of(level, from, FURTHEST).forEach((tier, middle) -> places.add(place(switch (tier) {
                case SMALL -> MentalPlace.Kind.SMALL_WRECK;
                case MEDIUM -> MentalPlace.Kind.MEDIUM_WRECK;
                case LARGE -> MentalPlace.Kind.LARGE_WRECK;
            }, from, middle.getCenter())));
        }
        return places;
    }

    private static MentalPlace place(MentalPlace.Kind kind, Vec3 from, Vec3 to) {
        return new MentalPlace(kind, bearing(from, to.x, to.z), MentalPlace.Distance.of(to.subtract(from).horizontalDistance()));
    }

    private static float bearing(Vec3 from, double x, double z) {
        return (float) (Mth.atan2(-(x - from.x), z - from.z) * Mth.RAD_TO_DEG);
    }

    /** Where they would respawn. */
    private static Optional<Vec3> home(ServerPlayer player) {
        BlockPos bed = player.getRespawnPosition();
        if (bed != null && player.getRespawnDimension() == player.level().dimension()) {
            return Optional.of(bed.getCenter());
        }
        ServerLevel overworld = player.server.overworld();
        return player.level() == overworld ? Optional.of(overworld.getSharedSpawnPos().getCenter()) : Optional.empty();
    }

    /** Their nearest dew collector that is still standing, as far as anyone can tell without going there. */
    private static Optional<Vec3> collector(ServerPlayer player) {
        for (GlobalPos place : player.getData(ArrakisAttachments.CHARACTER).collectors()) {
            ServerLevel level = player.server.getLevel(place.dimension());
            if (level != null && level.isLoaded(place.pos()) && !level.getBlockState(place.pos()).is(ArrakisBlocks.DEW_COLLECTOR)) {
                Characters.forgetCollector(player, place);
            }
        }
        return player.getData(ArrakisAttachments.CHARACTER).collectors().stream()
                .filter(place -> place.dimension() == player.level().dimension()).map(place -> place.pos().getCenter())
                .min(Comparator.comparingDouble(pos -> pos.distanceToSqr(player.position())));
    }

    /** The nearest rocks in different directions, leaving out the one they are standing on. */
    public static List<MentalPlace> rocks(DensityFunction islands, DensityFunction formations, Vec3 from) {
        List<MentalPlace> found = new ArrayList<>();
        for (int distance = NEAREST; distance <= FURTHEST && found.size() < MAX_ROCKS; distance += RING_STEP) {
            int steps = Mth.ceil(Math.PI * 2 * distance / RING_STEP);
            for (int i = 0; i < steps && found.size() < MAX_ROCKS; i++) {
                double angle = i * Math.PI * 2 / steps;
                Vec3 there = from.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
                if (!isRock(islands, formations, there) || isSameRock(islands, formations, from, there)) {
                    continue;
                }
                float bearing = bearing(from, there.x, there.z);
                if (found.stream().allMatch(place -> Math.abs(Mth.wrapDegrees(place.bearing() - bearing)) > APART)) {
                    found.add(new MentalPlace(MentalPlace.Kind.ROCKS, bearing, MentalPlace.Distance.of(distance)));
                }
            }
        }
        return found;
    }

    private static boolean isRock(DensityFunction islands, DensityFunction formations, Vec3 place) {
        int x = Mth.floor(place.x);
        int z = Mth.floor(place.z);
        return islands.compute(new DensityFunction.SinglePointContext(x, 0, z)) > CLIFF
                || formations.compute(new DensityFunction.SinglePointContext(x, FORMATION_HEIGHT, z)) > 0;
    }

    /** Whether there is rock all the way from here to there. */
    private static boolean isSameRock(DensityFunction islands, DensityFunction formations, Vec3 from, Vec3 there) {
        for (double along = 0; along < 1; along += 0.2) {
            if (!isRock(islands, formations, from.lerp(there, along))) {
                return false;
            }
        }
        return true;
    }
}
