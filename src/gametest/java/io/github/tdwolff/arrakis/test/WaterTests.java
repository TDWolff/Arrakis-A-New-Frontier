package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.DewCollectorBlock;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.DewFlaskItem;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WaterTests {
    private static final BlockPos COLLECTOR = new BlockPos(2, 2, 1);
    private static final int DAY = 24000;
    private static final int NIGHT = DewCollectorBlockEntity.DAWN - DewCollectorBlockEntity.DUSK;

    /** Runs a full bar down without a world. Returns how many ticks it lasted. */
    private static int ticksUntilDry(boolean sprinting, double sunlight, boolean onSand) {
        double heat = 0;
        double water = ThirstData.FULL;
        int ticks = 0;
        while (water > 0 && ticks < 200_000) {
            heat = Math.clamp(heat + Thirst.heatChange(sprinting, sunlight, onSand), 0, 1);
            water -= Thirst.rate(sprinting, sunlight, heat) * ThirstData.FULL / ArrakisConfig.WATER_TICKS.get();
            ticks++;
        }
        return ticks;
    }

    @GameTest(template = "empty")
    public static void sunDecidesHowLongWaterLasts(GameTestHelper helper) {
        int sand = ticksUntilDry(false, 1, true);
        int rock = ticksUntilDry(false, 1, false);
        int early = ticksUntilDry(false, 0.3, true);
        int shade = ticksUntilDry(false, 0, true);
        int sprint = ticksUntilDry(true, 1, true);
        helper.assertTrue(sand > 3600 && sand < 4800, "high sun on sand lasted " + sand);
        helper.assertTrue(rock > sand && early > sand && sprint < sand, "wrong order: " + sprint + ", " + sand + ", " + rock + ", " + early);
        helper.assertTrue(shade > ArrakisConfig.WATER_TICKS.get(), "shade lasted only " + shade);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void drainGrowsFasterAndFaster(GameTestHelper helper) {
        double last = 0;
        for (int step = 0; step < 10; step++) {
            double growth = Thirst.rate(false, 1, (step + 1) / 10.0) - Thirst.rate(false, 1, step / 10.0);
            helper.assertTrue(growth > last, "the drain stopped speeding up at step " + step);
            last = growth;
        }
        helper.assertTrue(Math.abs(Thirst.rate(false, 1, 1) - ArrakisConfig.HEAT_DRAIN.get()) < 0.001, "wrong drain at full heat");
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
    public static void standingInTheSunHeatsYouUp(GameTestHelper helper) {
        double heat = 0;
        for (int tick = 0; tick < 200; tick++) {
            heat += Thirst.heatChange(false, 1, true);
        }
        helper.assertTrue(Math.abs(heat - 0.1) < 0.001, "ten seconds in the sun gave " + heat);
        helper.assertTrue(Thirst.heatChange(false, 0, true) < 0, "shade does not cool");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void shadowsFollowTheSun(GameTestHelper helper) {
        var level = helper.getLevel();
        var sky = level.dimensionType();
        Vec3 eye = helper.absoluteVec(new Vec3(1.5, 100, 1.5));
        BlockPos at = BlockPos.containing(eye);
        float morning = sky.timeOfDay(2000);
        float noon = sky.timeOfDay(6000);
        float evening = sky.timeOfDay(10000);
        helper.assertTrue(Thirst.sunlight(level, eye, noon) == 1, "no sun at noon");
        helper.assertTrue(Thirst.sunlight(level, eye, sky.timeOfDay(500)) > 0, "no sun in the morning");
        helper.assertTrue(Thirst.sunlight(level, eye, sky.timeOfDay(500)) < 0.6, "the low sun is too strong");
        helper.assertTrue(Thirst.sunlight(level, eye, sky.timeOfDay(18000)) == 0, "the sun shines at night");
        // A wall to the east, where the sun comes up.
        for (int up = -1; up <= 2; up++) {
            level.setBlockAndUpdate(at.offset(1, up, 0), Blocks.STONE.defaultBlockState());
        }
        helper.assertTrue(Thirst.sunlight(level, eye, morning) == 0, "the wall casts no shadow in the morning");
        helper.assertTrue(Thirst.sunlight(level, eye, noon) == 1, "the wall casts a shadow at noon");
        helper.assertTrue(Thirst.sunlight(level, eye, evening) > 0, "the wall casts its shadow the wrong way");
        level.setBlockAndUpdate(at.above(20), Blocks.STONE.defaultBlockState());
        helper.assertTrue(Thirst.sunlight(level, eye, noon) == 0, "a roof gives no shade");
        level.setBlockAndUpdate(at.above(20), Blocks.GLASS.defaultBlockState());
        helper.assertTrue(Thirst.sunlight(level, eye, noon) == 1, "glass gives shade");
        for (int up = -1; up <= 2; up++) {
            level.removeBlock(at.offset(1, up, 0), false);
        }
        level.removeBlock(at.above(20), false);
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
        data.setHeat(0.5);
        Thirst.tick(player, data);
        helper.assertTrue(Thirst.canDrink(player), "a thirsty player cannot drink");
        float hot = data.heat();
        flask.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(data.heat() < hot, "a drink did not cool the player");
        helper.assertTrue(DewFlaskItem.drinks(flask) == 3 && data.water() == 3 + DewFlaskItem.DRINK, "a drink restored the wrong amount");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void thirstIsOffByDefaultAndOnlyOnArrakis(GameTestHelper helper) {
        helper.assertTrue(new GameRules().getBoolean(Thirst.rule), "thirst is off by default");
        var dry = helper.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Thirst.DRY);
        helper.assertTrue(dry.size() == 1 && dry.get(0).is(Arrakis.id("arrakis")), "wrong dry dimensions");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void suitsNeedHelmetAndChest(GameTestHelper helper) {
        for (StillsuitItem.Kind kind : StillsuitItem.Kind.values()) {
            helper.assertTrue(StillsuitItem.caught(kind, null, kind, kind) == 0, kind + " worked without a chest");
            helper.assertTrue(StillsuitItem.caught(null, kind, kind, kind) == 0, kind + " worked without a helmet");
            double both = StillsuitItem.caught(kind, kind, null, null);
            double three = StillsuitItem.caught(kind, kind, kind, null);
            helper.assertTrue(both > 0 && three > both && StillsuitItem.caught(kind, kind, kind, kind) > three + 0.1, kind + " does not build up");
        }
        var patchwork = StillsuitItem.Kind.PATCHWORK;
        var stillsuit = StillsuitItem.Kind.STILLSUIT;
        helper.assertTrue(StillsuitItem.caught(patchwork, patchwork, patchwork, patchwork) == 0.40, "wrong share for a sealed patchwork suit");
        helper.assertTrue(StillsuitItem.caught(stillsuit, stillsuit, stillsuit, stillsuit) == 0.75, "wrong share for a sealed stillsuit");
        helper.assertTrue(Math.abs(StillsuitItem.caught(stillsuit, stillsuit, patchwork, stillsuit) - 0.55) < 0.001, "a mixed suit counted as sealed");
        helper.succeed();
    }

    /** Takes it easy in the shade until dry, sipping whenever there is something in the pocket. */
    private static int ticksUntilDryIn(GameTestHelper helper, StillsuitItem.Kind kind) {
        Player player = player(helper);
        if (kind != null) {
            for (var item : ArrakisBlocks.SUITS) {
                if (item.get().kind == kind) {
                    player.setItemSlot(item.get().getEquipmentSlot(), item.toStack());
                }
            }
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        int ticks = 0;
        while (data.water() > 0 && ticks < 500_000) {
            Thirst.tick(player, data);
            StillsuitItem.sip(player);
            ticks++;
        }
        return ticks;
    }

    @GameTest(template = "empty")
    public static void suitsMakeWaterLast(GameTestHelper helper) {
        double bare = ticksUntilDryIn(helper, null);
        double patchwork = ticksUntilDryIn(helper, StillsuitItem.Kind.PATCHWORK) / bare;
        double stillsuit = ticksUntilDryIn(helper, StillsuitItem.Kind.STILLSUIT) / bare;
        helper.assertTrue(Math.abs(patchwork - 1 / 0.6) < 0.1, "a patchwork suit made water last " + patchwork + " times as long");
        helper.assertTrue(Math.abs(stillsuit - 4) < 0.25, "a stillsuit made water last " + stillsuit + " times as long");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pocketFillsAndIsSipped(GameTestHelper helper) {
        Player player = player(helper);
        for (var item : ArrakisBlocks.SUITS) {
            if (item.get().kind == StillsuitItem.Kind.STILLSUIT) {
                player.setItemSlot(item.get().getEquipmentSlot(), item.toStack());
            }
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        while (data.water() > 4) {
            Thirst.tick(player, data);
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        helper.assertTrue(StillsuitItem.pocket(chest) == 6, "the pocket holds " + StillsuitItem.pocket(chest));
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        helper.assertTrue(StillsuitItem.sip(player) == 0, "sipped without a mask");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(StillsuitItem.sip(player) == 6 && data.water() == 10 && StillsuitItem.pocket(chest) == 0, "the sip gave " + data.water());
        data.setWater(ThirstData.FULL - 1);
        chest.set(ArrakisBlocks.POCKET, 5);
        helper.assertTrue(StillsuitItem.sip(player) == 1 && StillsuitItem.pocket(chest) == 4, "a small sip wasted water");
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
