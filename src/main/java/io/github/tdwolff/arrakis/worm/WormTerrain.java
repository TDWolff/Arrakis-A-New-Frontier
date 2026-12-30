package io.github.tdwolff.arrakis.worm;

import net.minecraft.core.BlockPos;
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

    private WormTerrain() {}

    /** How far a place is from rock: 0 right beside it, 1 on wide open sand. Unloaded ground is taken to be sand. */
    public static float openness(Level level, Vec3 centre) {
        return openness(centre, column -> !level.hasChunkAt(column)
                || WormHearing.isHeardThrough(level, column.atY(height(level, column.getX(), column.getZ()) - 1)));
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

    public static int height(Level level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** Whether there is sand under the whole width of a worm heading in a direction. Unloaded ground doesn't count. */
    public static boolean isOpenSand(Level level, Vec3 centre, Vec3 direction, WormAge age) {
        int samples = Math.max(2, age.width / 7);
        for (int i = -samples; i <= samples; i++) {
            double across = age.width * 0.5 * i / samples;
            BlockPos column = BlockPos.containing(centre.x - direction.z * across, 0, centre.z + direction.x * across);
            if (!level.hasChunkAt(column)
                    || !WormHearing.isHeardThrough(level, column.atY(height(level, column.getX(), column.getZ()) - 1))) {
                return false;
            }
        }
        return true;
    }
}
