package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.world.OwnWildlife;
import io.github.tdwolff.arrakis.world.RockFormation;
import io.github.tdwolff.arrakis.worm.WormSpawner;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.BitSet;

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
                        rock += router.veinGap().compute(new DensityFunction.SinglePointContext(x, 70, z)) > 0 ? 1 : 0;
                        flat += height(router, x, z) < 68 ? 1 : 0;
                    }
                }
            }
            double rocky = rock / (double) deep;
            String found = "seed " + seed + ": rock " + rocky + ", flat " + flat / (double) deep;
            Arrakis.LOGGER.info(found);
            helper.assertTrue(rocky > 0.001 && rocky < 0.05, found);
            helper.assertTrue(flat > deep * 0.5 && flat < deep * 0.95, found);
        }
        helper.succeed();
    }

    /** Drum sand lies here and there: enough to come across, never so much that it can't be walked around. */
    @GameTest(template = "empty")
    public static void drumSandIsScattered(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, Arrakis.id("arrakis"))).value();
        for (long seed : SEEDS) {
            var noise = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed)
                    .getOrCreateNoise(ResourceKey.create(Registries.NOISE, Arrakis.id("drum_sand")));
            int drum = 0;
            int all = 0;
            for (int x = -REACH; x <= REACH; x += STEP) {
                for (int z = -REACH; z <= REACH; z += STEP) {
                    drum += noise.getValue(x, 0, z) >= 0.57 ? 1 : 0;
                    all++;
                }
            }
            double share = drum / (double) all;
            helper.assertTrue(share > 0.005 && share < 0.04, "seed " + seed + ": " + share + " of the land is drum sand");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rocksNeverFloat(GameTestHelper helper) {
        for (RockFormation.Kind kind : RockFormation.Kind.values()) {
            for (int seed = 0; seed < 12; seed++) {
                int loose = looseBlocks(new RockFormation(seed, kind));
                helper.assertTrue(loose == 0, kind + " " + seed + " has " + loose + " blocks in the air");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rocksFitTheirSquare(GameTestHelper helper) {
        int edge = RockFormation.REACH - 1;
        for (int seed = 0; seed < 2000; seed++) {
            RockFormation rock = new RockFormation(seed);
            for (int i = 0; i < 48; i++) {
                double angle = i * Math.PI / 24;
                for (int y = 0; y < 60; y += 4) {
                    helper.assertTrue(rock.inside(Math.cos(angle) * edge, y, Math.sin(angle) * edge) <= 0, "rock " + seed + " is cut off");
                }
            }
        }
        helper.succeed();
    }

    /** Counts rock that is not joined to the ground, by spreading up from the bottom. */
    private static int looseBlocks(RockFormation rock) {
        int width = 2 * RockFormation.REACH + 1;
        int height = RockFormation.TOP + 1;
        var solid = new BitSet(width * width * height);
        for (int i = 0; i < width * width * height; i++) {
            solid.set(i, rock.inside(i % width - RockFormation.REACH, i / (width * width), i / width % width - RockFormation.REACH) > 0);
        }
        var reached = new IntArrayList();
        for (int i = solid.nextSetBit(0); i >= 0 && i < width * width; i = solid.nextSetBit(i + 1)) {
            reached.add(i);
        }
        reached.forEach(solid::clear);
        int[] neighbours = {1, -1, width, -width, width * width, -width * width};
        while (!reached.isEmpty()) {
            int from = reached.removeInt(reached.size() - 1);
            for (int step : neighbours) {
                if (from + step >= 0 && solid.get(from + step)) {
                    solid.clear(from + step);
                    reached.add(from + step);
                }
            }
        }
        return solid.cardinality();
    }

    /** Nothing of Minecraft's own may turn up uninvited. */
    @GameTest(template = "empty")
    public static void onlyOurWildlifeComes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        for (String name : new String[] {"open_desert", "deep_desert", "rock_islands"}) {
            var biome = biomes.getOrThrow(ResourceKey.create(Registries.BIOME, Arrakis.id(name)));
            helper.assertTrue(biome.is(BiomeTags.WITHOUT_PATROL_SPAWNS) && biome.is(BiomeTags.WITHOUT_WANDERING_TRADER_SPAWNS), "patrols or traders come to " + name);
        }
        var arrakis = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, Arrakis.id("arrakis")));
        helper.assertTrue(arrakis.is(OwnWildlife.OWN_WILDLIFE), "phantoms come to Arrakis");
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
