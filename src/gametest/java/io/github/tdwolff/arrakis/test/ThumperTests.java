package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.SinkholeShape;
import io.github.tdwolff.arrakis.worm.ThumperBlockEntity;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import io.github.tdwolff.arrakis.worm.WormHearing;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThumperTests {
    private static final double SPRINT = 5.612 / 20;
    private static final double WALK = 4.317 / 20;
    private static final BlockPos PLACE = new BlockPos(26, 2, 8);

    @GameTest(template = "field", skyAccess = true)
    public static void eachTurnGivesTenThumps(GameTestHelper helper) {
        ThumperBlockEntity thumper = thumperOn(helper);
        thumper.wind();
        thumper.wind();
        int thumps = 0;
        int ticks = 0;
        while (thumper.isPounding() && ticks < 2000) {
            boolean up = thumper.lift(0) > 0;
            tick(helper, thumper);
            thumps += up && thumper.lift(0) == 0 ? 1 : 0;
            ticks++;
        }
        helper.assertTrue(ticks == 600 && thumps == 20, "it thumped " + thumps + " times in " + ticks + " ticks");
        helper.assertTrue(thumper.lift(0.5F) == 0, "it stopped with its top up");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void windsFourTurnsAtMost(GameTestHelper helper) {
        ThumperBlockEntity thumper = thumperOn(helper);
        for (int turn = 0; turn < 4; turn++) {
            helper.assertTrue(thumper.wind(), "turn " + turn + " did not take");
        }
        helper.assertTrue(!thumper.wind() && thumper.secondsLeft() == 60, "it was overwound");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void onlyStandsInSand(GameTestHelper helper) {
        field(helper);
        helper.setBlock(PLACE.below().east(), ArrakisBlocks.DESERT_ROCK.get());
        var state = ArrakisBlocks.THUMPER.get().defaultBlockState();
        helper.assertTrue(state.canSurvive(helper.getLevel(), helper.absolutePos(PLACE)), "it did not hold in sand");
        helper.assertTrue(!state.canSurvive(helper.getLevel(), helper.absolutePos(PLACE.east())), "it held in rock");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void wormGoesForTheLouder(GameTestHelper helper) {
        field(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(20, 2, 4)));
        player.setSprinting(true);
        move(player, SPRINT, 600);
        helper.assertTrue(player.getData(ArrakisAttachments.WORM_NOISE).heard(), "the player was not heard");
        WormEntity worm = worm(helper);
        worm.hunt(player);
        worm.hearThump(helper.absolutePos(PLACE));
        worm.tick();
        helper.assertTrue(!worm.isAfterThumper(), "the thumper drowned out a sprint");
        player.setSprinting(false);
        move(player, WALK, 60);
        worm.tick();
        helper.assertTrue(worm.isAfterThumper(), "a walk drowned out the thumper");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void chargeEatsTheThumper(GameTestHelper helper) {
        thumperOn(helper);
        helper.setBlock(new BlockPos(20, 2, 8), Blocks.OAK_PLANKS);
        WormEntity worm = worm(helper);
        worm.strikeFromBelow(false);
        worm.hearThump(helper.absolutePos(PLACE));
        withoutGriefing(helper, () -> {
            for (int i = 0; i < 1000 && !worm.isDiving(); i++) {
                worm.tick();
            }
        });
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(20, 2, 8));
        assertEaten(helper);
    }

    @GameTest(template = "field", skyAccess = true)
    public static void wormLosesASilentThumper(GameTestHelper helper) {
        field(helper);
        WormEntity worm = worm(helper);
        worm.hearThump(helper.absolutePos(PLACE));
        worm.tick();
        helper.assertTrue(worm.isAfterThumper() && !worm.isDiving(), "the worm did not hear it");
        helper.runAfterDelay(60, () -> {
            // It may be showing itself first, and that is not cut short.
            for (int i = 0; i < 200 && !worm.isDiving() && !worm.isRemoved(); i++) {
                worm.tick();
            }
            helper.assertTrue(worm.isDiving() || worm.isRemoved(), "the worm kept coming");
            helper.succeed();
        });
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void sinkholeEatsTheThumper(GameTestHelper helper) {
        for (int x = 0; x < 17; x++) {
            for (int z = 0; z < 17; z++) {
                for (int y = 0; y <= 18; y++) {
                    helper.setBlock(new BlockPos(x, y, z), y == 0 ? ArrakisBlocks.DESERT_ROCK.get() : ArrakisBlocks.DUNE_SAND.get());
                }
            }
        }
        BlockPos place = new BlockPos(8, 19, 8);
        helper.setBlock(place, ArrakisBlocks.THUMPER.get());
        withoutGriefing(helper, () -> {
            SinkholeEntity hole = SinkholeEntity.open(helper.getLevel(), helper.absoluteVec(new Vec3(8.5, 19, 8.5)), WormAge.JUVENILE);
            while (hole.time(0) < SinkholeShape.of(WormAge.JUVENILE).end() && !hole.isRemoved()) {
                hole.tick();
            }
        });
        helper.assertBlockPresent(Blocks.AIR, place);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), place.below());
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void thumpersCallOlderWorms(GameTestHelper helper) {
        for (float remoteness : new float[]{0, 1}) {
            int[] footsteps = countAges(remoteness, 0);
            int[] halfway = countAges(remoteness, 0.5F);
            int[] open = countAges(remoteness, 1);
            helper.assertTrue(footsteps[1] < halfway[1] && halfway[1] < open[1], "adults did not become more common");
            if (remoteness == 0) {
                helper.assertTrue(open[2] == 0, "the grandfather came near spawn");
            } else {
                helper.assertTrue(open[2] > 1800 && open[2] < 2200, "the grandfather came " + open[2] + " times in 10000");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void rockKeepsOlderWormsAway(GameTestHelper helper) {
        helper.assertTrue(WormTerrain.openness(Vec3.ZERO, column -> true) == 1, "open sand did not count as open");
        helper.assertTrue(WormTerrain.openness(Vec3.ZERO, column -> column.getX() < 30) == 0.375F, "rock 30 blocks away was misjudged");
        field(helper);
        for (int z = 0; z < 16; z++) {
            helper.setBlock(new BlockPos(30, 1, z), ArrakisBlocks.DESERT_ROCK.get());
            helper.setBlock(new BlockPos(30, 2, z), ArrakisBlocks.DESERT_ROCK.get());
        }
        float beside = WormTerrain.openness(helper.getLevel(), helper.absoluteVec(new Vec3(22.5, 2, 8.5)));
        helper.assertTrue(beside == 0, "a place beside rock counted as open: " + beside);
        helper.succeed();
    }

    private static int[] countAges(float remoteness, float lure) {
        int[] counts = new int[WormAge.values().length];
        var random = RandomSource.create(1);
        for (int i = 0; i < 10000; i++) {
            counts[WormAge.pick(random, remoteness, remoteness >= 1, lure).ordinal()]++;
        }
        return counts;
    }

    private static void assertEaten(GameTestHelper helper) {
        helper.assertBlockPresent(Blocks.AIR, PLACE);
        var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(PLACE)).inflate(6));
        helper.assertTrue(items.isEmpty(), "the worm left the thumper behind");
        helper.succeed();
    }

    /** Runs within one tick, so other tests never see the changed rule. */
    private static void withoutGriefing(GameTestHelper helper, Runnable action) {
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        rule.set(false, helper.getLevel().getServer());
        try {
            action.run();
        } finally {
            rule.set(true, helper.getLevel().getServer());
        }
    }

    /** Moves a player back and forth across the sand. */
    private static void move(Player player, double speed, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.setPos(player.position().add(i % 20 < 10 ? speed : -speed, 0, 0));
            player.setOnGround(true);
            WormHearing.listen(player);
        }
    }

    private static void tick(GameTestHelper helper, ThumperBlockEntity thumper) {
        var state = thumper.getBlockState();
        ArrakisBlocks.THUMPER.get().getTicker(helper.getLevel(), state, ArrakisBlocks.THUMPER_ENTITY.get())
                .tick(helper.getLevel(), thumper.getBlockPos(), state, thumper);
    }

    private static ThumperBlockEntity thumperOn(GameTestHelper helper) {
        field(helper);
        helper.setBlock(PLACE, ArrakisBlocks.THUMPER.get());
        return helper.getBlockEntity(PLACE);
    }

    private static void field(GameTestHelper helper) {
        for (int x = 0; x < 40; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(new BlockPos(x, 0, z), ArrakisBlocks.DARK_DESERT_ROCK.get());
                helper.setBlock(new BlockPos(x, 1, z), ArrakisBlocks.DUNE_SAND.get());
            }
        }
    }

    private static WormEntity worm(GameTestHelper helper) {
        WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), helper.getLevel());
        worm.setAge(WormAge.JUVENILE);
        worm.setPos(helper.absoluteVec(new Vec3(2, 2, 8)));
        worm.setYRot(-90);
        return worm;
    }
}
