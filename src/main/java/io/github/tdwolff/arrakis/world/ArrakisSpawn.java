package io.github.tdwolff.arrakis.world;

import io.github.tdwolff.arrakis.Arrakis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Places the world spawn on the nearest rock island. Vanilla's own search may settle for nearby sand. */
public final class ArrakisSpawn {
    private static final ResourceKey<DimensionType> ARRAKIS =
            ResourceKey.create(Registries.DIMENSION_TYPE, Arrakis.id("arrakis"));

    /** The rock mask on the lowest terrace, above the first cliff. See the rock_height density function. */
    private static final double TERRACE_MIN = 0.31;
    private static final double TERRACE_MAX = 0.36;
    /** New players are scattered up to 10 blocks from the spawn point, so there must be rock at least this far out. */
    private static final int MARGIN = 16;
    private static final int STEP = 16;
    private static final int MAX_RADIUS = 4096;

    private ArrakisSpawn() {}

    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimensionTypeRegistration().is(ARRAKIS)) {
            return;
        }
        var random = level.getChunkSource().randomState();
        BlockPos column = findTerrace(random.router().continents());
        if (column == null) {
            Arrakis.LOGGER.warn("No rock within {} blocks of the origin, using the default spawn", MAX_RADIUS);
            return;
        }
        int y = level.getChunkSource().getGenerator().getBaseHeight(
                column.getX(), column.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, random);
        event.getSettings().setSpawn(column.atY(y), 0);
        event.setCanceled(true);
    }

    private static BlockPos findTerrace(DensityFunction rockMask) {
        for (int radius = 0; radius <= MAX_RADIUS; radius += STEP) {
            for (int x = -radius; x <= radius; x += STEP) {
                // Only the outline of each square is new.
                int stepZ = Math.abs(x) == radius ? STEP : Math.max(STEP, radius * 2);
                for (int z = -radius; z <= radius; z += stepZ) {
                    if (isTerrace(rockMask, x, z)) {
                        return new BlockPos(x, 0, z);
                    }
                }
            }
        }
        return null;
    }

    private static boolean isTerrace(DensityFunction rockMask, int x, int z) {
        if (sample(rockMask, x, z) > TERRACE_MAX) {
            return false;
        }
        for (int dx = -MARGIN; dx <= MARGIN; dx += MARGIN) {
            for (int dz = -MARGIN; dz <= MARGIN; dz += MARGIN) {
                if (sample(rockMask, x + dx, z + dz) < TERRACE_MIN) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double sample(DensityFunction rockMask, int x, int z) {
        return rockMask.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }
}
