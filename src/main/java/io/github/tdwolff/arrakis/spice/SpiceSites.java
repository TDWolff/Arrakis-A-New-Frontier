package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.worm.WormSpawner;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Looks for open sand. Works from the shape of the land alone, so nothing has to be loaded for it. */
final class SpiceSites {
    private static final int TRIES = 24;
    private static final int GROUND = 64;
    /** Sand has to be open this far around a blow, with no more of a slope than a dune has. */
    private static final int ROOM = 5;
    private static final int UNEVEN = 14;

    /** Land with spice under it. */
    private static final TagKey<Biome> SPICY = TagKey.create(Registries.BIOME, Arrakis.id("spice_blows"));

    record Site(int x, int z, SpiceSize size) {}

    private SpiceSites() {}

    /** A random place around someone, or null if there is no open sand near them. */
    static Site find(ServerLevel level, Vec3 around) {
        RandomSource random = level.getRandom();
        int reach = ArrakisConfig.SPICE_BLOW_CHUNKS.get() * 16;
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            // The root spreads them evenly over the circle, not bunched up in the middle.
            double distance = Math.sqrt(random.nextDouble()) * reach;
            int x = Mth.floor(around.x + Math.cos(angle) * distance);
            int z = Mth.floor(around.z + Math.sin(angle) * distance);
            SpiceSize size = SpiceSize.pick(random, isIn(level, x, z, WormSpawner.DEEP_DESERT));
            if (isOpen(level, x, z, size)) {
                return new Site(x, z, size);
            }
        }
        return null;
    }

    private static boolean isOpen(ServerLevel level, int x, int z, SpiceSize size) {
        TagKey<Biome> land = size == SpiceSize.LARGE ? WormSpawner.DEEP_DESERT : SPICY;
        int room = size.widest + ROOM;
        if (!isIn(level, x, z, land) || SafeZones.isWithin(level, x, z, room)) {
            return false;
        }
        int lowest = height(level, x, z);
        int highest = lowest;
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int atX = x + (int) (Math.cos(angle) * room);
            int atZ = z + (int) (Math.sin(angle) * room);
            int height = height(level, atX, atZ);
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
            // Rock formations stand far taller than any dune.
            if (highest - lowest > UNEVEN || !isIn(level, atX, atZ, land)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isIn(ServerLevel level, int x, int z, TagKey<Biome> land) {
        return level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(GROUND), QuartPos.fromBlock(z)).is(land);
    }

    private static int height(ServerLevel level, int x, int z) {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }
}
