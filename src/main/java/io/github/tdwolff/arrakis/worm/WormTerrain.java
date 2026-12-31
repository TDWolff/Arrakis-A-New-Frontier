package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.wreck.SafeZones;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** Where worms can travel. */
public final class WormTerrain {
    /** Sand this far from any rock is wide open. */
    private static final int OPEN = 64;
    private static final int OPEN_STEP = 8;
    private static final int OPEN_DIRECTIONS = 16;

    /** Heights along a worm's path are measured this far apart, in widths. */
    public static final double RIDE_STEP = 0.1;
    /** Peaks thinner than about one width, or twice this many steps, are ploughed through instead of climbed. */
    private static final int THIN = 5;
    /** The body is too stiff to follow anything shorter than this many steps either way. */
    private static final int STIFFNESS = 7;

    /** How far down to look for sand under whatever is built above it. */
    private static final int OVERHEAD = 96;

    private WormTerrain() {}

    /**
     * The height a worm rides at. It follows the broad shape of the land, but goes straight through any part of a dune
     * that is thinner than the worm is wide, however tall.
     */
    public static double rideHeight(Level level, Vec3 centre, Vec3 ahead, double width) {
        int reach = THIN * 2 + STIFFNESS;
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        double[] ground = new double[reach * 2 + 1];
        for (int i = 0; i < ground.length; i++) {
            ground[i] = groundAcross(level, centre.add(ahead.scale((i - reach) * RIDE_STEP * width)), side, width);
        }
        return ride(ground)[reach];
    }

    /** The same for a whole path of ground heights, one every {@link #RIDE_STEP}. */
    public static double[] ride(double[] ground) {
        double[] shaved = highest(lowest(ground));
        double[] smooth = new double[ground.length];
        for (int i = 0; i < ground.length; i++) {
            double total = 0;
            double weights = 0;
            for (int j = Math.max(0, i - STIFFNESS); j <= Math.min(ground.length - 1, i + STIFFNESS); j++) {
                double weight = STIFFNESS + 1 - Math.abs(i - j);
                total += shaved[j] * weight;
                weights += weight;
            }
            smooth[i] = total / weights;
        }
        return smooth;
    }

    /** How much of the top of a column a worm goes through instead of over, because it is thin one way or the other. */
    static double thinPart(Level level, int x, int z, Vec3 ahead, Vec3 side, double width) {
        int height = ground(level, x, z);
        return height - Math.min(shaved(level, x, z, height, ahead, width), shaved(level, x, z, height, side, width));
    }

    /** The height of a column once everything thin along a line through it is gone. */
    private static double shaved(Level level, int x, int z, int height, Vec3 line, double width) {
        double[] heights = new double[THIN * 4 + 1];
        for (int i = 0; i < heights.length; i++) {
            double along = (i - THIN * 2) * RIDE_STEP * width;
            heights[i] = height(level, Mth.floor(x + 0.5 + line.x * along), Mth.floor(z + 0.5 + line.z * along), height);
        }
        double best = Double.NEGATIVE_INFINITY;
        for (int start = 0; start <= THIN * 2; start++) {
            double lowest = height;
            for (int i = start; i <= start + THIN * 2; i++) {
                lowest = Math.min(lowest, heights[i]);
            }
            best = Math.max(best, lowest);
        }
        return best;
    }

    /** The ground under the middle of the body. A thin ridge along only part of it doesn't count. */
    public static double groundAcross(Level level, Vec3 centre, Vec3 side, double width) {
        double left = ground(level, centre.add(side.scale(-0.25 * width)), centre.y);
        double middle = ground(level, centre, centre.y);
        double right = ground(level, centre.add(side.scale(0.25 * width)), centre.y);
        return Math.max(Math.min(left, right), Math.min(Math.max(left, right), middle));
    }

    /** The height of the ground, smoothed between block centres. */
    private static double ground(Level level, Vec3 at, double unknown) {
        int x = Mth.floor(at.x - 0.5);
        int z = Mth.floor(at.z - 0.5);
        return Mth.lerp2(at.x - 0.5 - x, at.z - 0.5 - z, height(level, x, z, unknown), height(level, x + 1, z, unknown),
                height(level, x, z + 1, unknown), height(level, x + 1, z + 1, unknown));
    }

    /** Land that isn't loaded, or isn't there, must not drag the worm down. */
    private static double height(Level level, int x, int z, double unknown) {
        int height = ground(level, x, z);
        return height <= level.getMinBuildHeight() ? unknown : height;
    }

    private static double[] lowest(double[] heights) {
        double[] result = new double[heights.length];
        for (int i = 0; i < heights.length; i++) {
            result[i] = heights[i];
            for (int j = Math.max(0, i - THIN); j <= Math.min(heights.length - 1, i + THIN); j++) {
                result[i] = Math.min(result[i], heights[j]);
            }
        }
        return result;
    }

    private static double[] highest(double[] heights) {
        double[] result = new double[heights.length];
        for (int i = 0; i < heights.length; i++) {
            result[i] = heights[i];
            for (int j = Math.max(0, i - THIN); j <= Math.min(heights.length - 1, i + THIN); j++) {
                result[i] = Math.max(result[i], heights[j]);
            }
        }
        return result;
    }

    /** How far a place is from rock: 0 right beside it, 1 on wide open sand. Unloaded ground is taken to be sand. */
    public static float openness(Level level, Vec3 centre) {
        return openness(centre, column -> !level.hasChunkAt(column)
                || isSand(level, column.getX(), column.getZ()));
    }

    public static float openness(Vec3 centre, Predicate<BlockPos> isSand) {
        for (int distance = OPEN_STEP; distance <= OPEN; distance += OPEN_STEP) {
            for (int i = 0; i < OPEN_DIRECTIONS; i++) {
                double angle = i * Math.PI * 2 / OPEN_DIRECTIONS;
                if (!isSand.test(BlockPos.containing(centre.x + Math.cos(angle) * distance, 0, centre.z + Math.sin(angle) * distance))) {
                    return (distance - OPEN_STEP) / (float) OPEN;
                }
            }
        }
        return 1;
    }

    /** Whether a worm can go through here. What people build over the sand is no obstacle, but two layers of rock are. */
    private static boolean isSand(Level level, int x, int z) {
        return sandHeight(level, x, z) != Integer.MIN_VALUE;
    }

    /** The top of the sand, whatever is built on or over it, or MIN_VALUE if there is only rock. */
    private static int sandHeight(Level level, int x, int z) {
        var pos = new BlockPos.MutableBlockPos(x, height(level, x, z) - 1, z);
        int rock = 0;
        for (int i = 0; i < OVERHEAD && pos.getY() >= level.getMinBuildHeight(); i++, pos.move(0, -1, 0)) {
            var state = level.getBlockState(pos);
            if (state.is(WormHearing.CARRIES_VIBRATIONS)) {
                return pos.getY() + 1;
            }
            if (state.is(WormHearing.WORM_PROOF) && ++rock >= WormHearing.SAFE_ROCK) {
                break;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** The ground as a worm knows it: the sand under anything built, or the top of the rock. */
    static int ground(Level level, int x, int z) {
        int sand = sandHeight(level, x, z);
        return sand == Integer.MIN_VALUE ? height(level, x, z) : sand;
    }

    public static int height(Level level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** Whether there is sand under the whole width of a worm heading in a direction. Unloaded ground doesn't count. */
    public static boolean isOpenSand(Level level, Vec3 centre, Vec3 direction, WormAge age) {
        // Not even the nose or the flanks may enter the safe ground around a wreck.
        if (level instanceof ServerLevel server && SafeZones.isWithin(server, centre.x, centre.z, age.width * 0.5)) {
            return false;
        }
        int samples = Math.max(2, age.width / 7);
        for (int i = -samples; i <= samples; i++) {
            double across = age.width * 0.5 * i / samples;
            BlockPos column = BlockPos.containing(centre.x - direction.z * across, 0, centre.z + direction.x * across);
            if (!level.hasChunkAt(column) || !isSand(level, column.getX(), column.getZ())) {
                return false;
            }
        }
        return true;
    }
}
