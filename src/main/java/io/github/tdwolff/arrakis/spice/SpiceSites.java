package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.worm.WormSpawner;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Looks for open sand in the Deep Desert. Works from the shape of the land alone, so nothing has to be loaded for it. */
final class SpiceSites {
    private static final int TRIES = 24;
    private static final int GROUND = 64;
    /** Sand around a site has to be open this far out, with no more of a slope than a dune has. */
    private static final int ROOM = 18;
    private static final int UNEVEN = 14;

    private SpiceSites() {}

    /** A random place around someone, or null if they are too far from the Deep Desert. */
    static BlockPos find(ServerLevel level, Vec3 around) {
        RandomSource random = level.getRandom();
        int reach = ArrakisConfig.SPICE_BLOW_CHUNKS.get() * 16;
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            // The root spreads them evenly over the circle, not bunched up in the middle.
            double distance = Math.sqrt(random.nextDouble()) * reach;
            int x = Mth.floor(around.x + Math.cos(angle) * distance);
            int z = Mth.floor(around.z + Math.sin(angle) * distance);
            if (isOpen(level, x, z)) {
                return new BlockPos(x, GROUND, z);
            }
        }
        return null;
    }

    private static boolean isOpen(ServerLevel level, int x, int z) {
        if (!isDeep(level, x, z) || SafeZones.isWithin(level, x, z, ROOM)) {
            return false;
        }
        int lowest = height(level, x, z);
        int highest = lowest;
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int atX = x + (int) (Math.cos(angle) * ROOM);
            int atZ = z + (int) (Math.sin(angle) * ROOM);
            int height = height(level, atX, atZ);
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
            // Rock formations stand far taller than any dune.
            if (highest - lowest > UNEVEN || !isDeep(level, atX, atZ)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isDeep(ServerLevel level, int x, int z) {
        return level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(GROUND), QuartPos.fromBlock(z)).is(WormSpawner.DEEP_DESERT);
    }

    private static int height(ServerLevel level, int x, int z) {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }
}
