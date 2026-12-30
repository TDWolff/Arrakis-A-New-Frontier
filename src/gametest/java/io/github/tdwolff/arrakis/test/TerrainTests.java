package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.worm.WormSpawner;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks the shape of the world straight from its density functions, without making any chunks. */
@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerrainTests {
    private static final long[] SEEDS = {1, 42, 20261230};
    /** Deep desert is all there is beyond this, give or take a wavy edge. */
    private static final int RING = 2000;
    private static final int EDGE = 300;
    private static final int REACH = 6000;
    private static final int STEP = 24;
    /** Biomes turn to rock above this. See the world preset. */
    private static final double ROCK = 0.22;

    @GameTest(template = "empty")
    public static void deepDesertIsARingOfMostlySand(GameTestHelper helper) {
        for (long seed : SEEDS) {
            NoiseRouter router = router(helper, seed);
            int deep = 0;
            int rock = 0;
            int flat = 0;
            for (int x = -REACH; x <= REACH; x += STEP) {
                for (int z = -REACH; z <= REACH; z += STEP) {
                    double distance = Math.hypot(x, z);
                    boolean isDeep = at(router.erosion(), x, z) > 0;
                    helper.assertTrue(isDeep ? distance > RING - EDGE : distance < RING + EDGE, "wrong side of the ring at " + x + ", " + z);
                    if (isDeep) {
                        deep++;
                        rock += at(router.continents(), x, z) > ROCK ? 1 : 0;
                        flat += height(router, x, z) < 68 ? 1 : 0;
                    }
                }
            }
            double rocky = rock / (double) deep;
            String found = "seed " + seed + ": rock " + rocky + ", flat " + flat / (double) deep;
            Arrakis.LOGGER.info(found);
            helper.assertTrue(rocky > 0.001 && rocky < 0.03, found);
            helper.assertTrue(flat > deep * 0.5 && flat < deep * 0.95, found);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deepDesertHasItsTag(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        var tagged = biomes.getOrThrow(WormSpawner.DEEP_DESERT);
        helper.assertTrue(tagged.size() == 1 && tagged.get(0).is(Arrakis.id("deep_desert")), "wrong deep desert");
        helper.succeed();
    }

    static NoiseRouter router(GameTestHelper helper, long seed) {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, Arrakis.id("arrakis"))).value();
        return RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed).router();
    }

    /** Density falls by 1 every 64 blocks, so one sample gives the height of the ground. */
    static double height(NoiseRouter router, int x, int z) {
        return at(router.initialDensityWithoutJaggedness(), x, z) * 64;
    }

    static double at(DensityFunction function, int x, int z) {
        return function.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }
}
