package io.github.tdwolff.arrakis.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Where worms can travel. */
public final class WormTerrain {
    private WormTerrain() {}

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
