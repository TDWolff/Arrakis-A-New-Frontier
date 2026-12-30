package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.DewCollectorBlock;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.DewFlaskItem;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WaterTests {
    private static final BlockPos COLLECTOR = new BlockPos(2, 2, 1);
    private static final int DAY = 24000;
    private static final int NIGHT = DewCollectorBlockEntity.DAWN - DewCollectorBlockEntity.DUSK;

    @GameTest(template = "empty", skyAccess = true)
    public static void fullBarLastsAboutADay(GameTestHelper helper) {
        Player player = player(helper);
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        int ticks = 0;
        while (data.water() > 0 && ticks < 100_000) {
            Thirst.tick(player, data);
            ticks++;
        }
        int full = ArrakisConfig.WATER_TICKS.get();
        helper.assertTrue(ticks > full * 0.45 && ticks < full * 1.4, "a full bar lasted " + ticks + " ticks");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void runningDryKillsInFortySeconds(GameTestHelper helper) {
        Player player = player(helper);
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        data.setWater(0);
        Thirst.tick(player, data);
        helper.assertTrue(player.getHealth() == 19, "thirst did not hurt at once");
        player.heal(5);
        helper.assertTrue(player.getHealth() == 19, "wounds healed without water");
        int ticks = 1;
        while (!player.isDeadOrDying() && ticks < 2000) {
            Thirst.tick(player, data);
            ticks++;
        }
        helper.assertTrue(ticks > 700 && ticks < 840, "thirst took " + ticks + " ticks to kill");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sunAndSprintingUseMoreWater(GameTestHelper helper) {
        double easy = Thirst.rate(false, true, true, 1000);
        helper.assertTrue(easy == 1, "an easy morning uses " + easy);
        helper.assertTrue(Thirst.rate(false, true, true, 6000) == 2, "midday sand is not hot");
        helper.assertTrue(Thirst.rate(false, true, false, 6000) == 1, "midday rock is hot");
        helper.assertTrue(Thirst.rate(false, false, true, 6000) < easy, "shade does not help");
        helper.assertTrue(Thirst.rate(false, true, true, DAY * 3 + 18000) < easy, "night does not help");
        helper.assertTrue(Thirst.rate(true, true, true, 1000) > easy, "sprinting is free");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void collectorFillsOvernightOnRock(GameTestHelper helper) {
        var collector = collectorOn(helper, ArrakisBlocks.DESERT_ROCK.get());
        // Put up at dusk, and watched for a whole night.
        collector.gather(1000, DewCollectorBlockEntity.DUSK, 0);
        int last = 0;
        for (int passed = 625; passed <= NIGHT; passed += 625) {
            collector.gather(1000 + passed, DewCollectorBlockEntity.DUSK + passed, 0);
            int water = helper.getBlockState(COLLECTOR).getValue(DewCollectorBlock.WATER);
            helper.assertTrue(water == last + 1, "the water jumped from " + last + " to " + water);
            last = water;
        }
        helper.assertTrue(collector.drinks() == 4, "a night gave " + collector.drinks() + " drinks");
        collector.gather(1000 + DAY * 5L, DewCollectorBlockEntity.DUSK, 0);
        helper.assertTrue(collector.drinks() == 4, "the basin overflowed");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void collectorPutUpLateGivesLess(GameTestHelper helper) {
        var collector = collectorOn(helper, ArrakisBlocks.DESERT_ROCK.get());
        collector.gather(5000, 18000, 0);
        helper.assertTrue(collector.drinks() == 0, "a new collector already had water");
        collector.gather(5000 + 7000, DAY + 1000, 0);
        helper.assertTrue(collector.drinks() == 2, "half a night gave " + collector.drinks() + " drinks");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void sleepingCountsButChangingTheClockDoesNot(GameTestHelper helper) {
        var collector = collectorOn(helper, ArrakisBlocks.DESERT_ROCK.get());
        collector.gather(100, DewCollectorBlockEntity.DUSK, 0);
        collector.gather(120, DewCollectorBlockEntity.DAWN + 20, 0);
        helper.assertTrue(collector.drinks() == 0, "changing the clock made water");
        collector.gather(140, DAY, NIGHT / 2);
        helper.assertTrue(collector.drinks() == 2, "sleeping half the night gave " + collector.drinks() + " drinks");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void collectorNeedsRockAndSky(GameTestHelper helper) {
        var onSand = collectorOn(helper, ArrakisBlocks.DUNE_SAND.get());
        onSand.gather(0, 0, 0);
        onSand.gather(DAY, DAY, 0);
        helper.assertTrue(onSand.drinks() == 0, "dew formed on sand");
        var roofed = collectorOn(helper, ArrakisBlocks.DESERT_ROCK.get());
        helper.setBlock(COLLECTOR.above(2), Blocks.STONE);
        roofed.gather(0, 0, 0);
        roofed.gather(DAY, DAY, 0);
        helper.assertTrue(roofed.drinks() == 0, "dew formed under a roof");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void flaskFillsAndIsDrunk(GameTestHelper helper) {
        var collector = collectorOn(helper, ArrakisBlocks.DESERT_ROCK.get());
        collector.gather(0, 0, 0);
        collector.gather(DAY, DAY, 0);
        Player player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, DewFlaskItem.withDrinks(ArrakisBlocks.DEW_FLASK.toStack(), 1));
        helper.useBlock(COLLECTOR, player);
        ItemStack flask = player.getMainHandItem();
        helper.assertTrue(DewFlaskItem.drinks(flask) == 4 && collector.drinks() == 1, "the flask did not take just what it needed");

        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        helper.assertTrue(!Thirst.canDrink(player), "a player who is not thirsty can drink");
        data.setWater(3);
        Thirst.tick(player, data);
        helper.assertTrue(Thirst.canDrink(player), "a thirsty player cannot drink");
        flask.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(DewFlaskItem.drinks(flask) == 3 && data.water() == 3 + DewFlaskItem.DRINK, "a drink restored the wrong amount");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void thirstIsOffByDefaultAndOnlyOnArrakis(GameTestHelper helper) {
        helper.assertTrue(!helper.getLevel().getGameRules().getBoolean(Thirst.rule), "thirst is on by default");
        var dry = helper.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Thirst.DRY);
        helper.assertTrue(dry.size() == 1 && dry.get(0).is(Arrakis.id("arrakis")), "wrong dry dimensions");
        helper.succeed();
    }

    private static DewCollectorBlockEntity collectorOn(GameTestHelper helper, Block ground) {
        helper.setBlock(COLLECTOR.below(2), Blocks.STONE);
        helper.setBlock(COLLECTOR.below(), ground);
        helper.setBlock(COLLECTOR, Blocks.AIR);
        helper.setBlock(COLLECTOR, ArrakisBlocks.DEW_COLLECTOR.get());
        return helper.getBlockEntity(COLLECTOR);
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(1, 3, 1)).getCenter());
        return player;
    }
}
