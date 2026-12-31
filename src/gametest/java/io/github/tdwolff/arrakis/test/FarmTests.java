package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.farm.DampCropBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlockEntity;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.WaterJugItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarmTests {
    private static final BlockPos SAND = new BlockPos(1, 2, 1);
    private static final BlockPos PLANT = SAND.above();
    private static final int NIGHT = DewCollectorBlockEntity.DAWN - DewCollectorBlockEntity.DUSK;

    @GameTest(template = "empty", skyAccess = true)
    public static void tuberRipensInTwoNights(GameTestHelper helper) {
        var sand = plot(helper);
        use(helper, SAND, ArrakisGear.SAND_TUBER.toStack());
        helper.assertBlockPresent(FarmBlocks.SAND_TUBER_CROP.get(), PLANT);
        sleep(sand, 1);
        helper.assertBlockProperty(PLANT, DampCropBlock.AGE, 1);
        sleep(sand, 2);
        helper.assertBlockProperty(PLANT, DampCropBlock.AGE, DampCropBlock.RIPE);
        for (int i = 0; i < 50; i++) {
            int tubers = Block.getDrops(helper.getBlockState(PLANT), helper.getLevel(), helper.absolutePos(PLANT), null).stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(tubers == 3 || tubers == 4, "a harvest gave " + tubers);
        }
        helper.setBlock(PLANT, Blocks.AIR);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), SAND);
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void sunDriesSandAndPlantWaits(GameTestHelper helper) {
        var sand = plot(helper);
        use(helper, SAND, ArrakisGear.SAND_TUBER.toStack());
        sleep(sand, 1);
        noon(sand, 3);
        helper.assertBlockProperty(SAND, DampSandBlock.WETNESS, DampSandBlock.DRYING);
        noon(sand, 3);
        helper.assertBlockProperty(SAND, DampSandBlock.WETNESS, DampSandBlock.DRY);
        sand.pass(1_000_000, 18000, 5L * NIGHT);
        helper.assertBlockProperty(PLANT, DampCropBlock.AGE, 1);
        DampSandBlock.water(helper.getLevel(), helper.absolutePos(SAND));
        helper.assertBlockProperty(SAND, DampSandBlock.WETNESS, DampSandBlock.WET);
        sand.pass(1_000_000, 18000, 6L * NIGHT);
        helper.assertBlockProperty(PLANT, DampCropBlock.AGE, DampCropBlock.RIPE);
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void bareSandDriesUnlessCovered(GameTestHelper helper) {
        var sand = plot(helper);
        noon(sand, 6);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), SAND);
        sand = plot(helper);
        use(helper, SAND, ArrakisBlocks.DESERT_FIBRE.toStack());
        helper.assertBlockProperty(SAND, DampSandBlock.COVERED, true);
        noon(sand, 20);
        helper.assertBlockProperty(SAND, DampSandBlock.WETNESS, DampSandBlock.WET);
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void stickGrowsIntoBush(GameTestHelper helper) {
        var sand = plot(helper);
        use(helper, SAND, ArrakisBlocks.DESERT_FIBRE.toStack());
        use(helper, SAND, new ItemStack(Items.STICK));
        helper.assertBlockPresent(FarmBlocks.SCRUB_CUTTING.get(), PLANT);
        sleep(sand, 2);
        helper.assertBlockPresent(ArrakisBlocks.SCRUB_BUSH.get(), PLANT);
        helper.setBlock(PLANT, Blocks.AIR);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), SAND);
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void collectorWatersSandBesideIt(GameTestHelper helper) {
        BlockPos rock = SAND.east();
        helper.setBlock(SAND.below(), Blocks.STONE);
        helper.setBlock(SAND, ArrakisBlocks.DUNE_SAND.get());
        helper.setBlock(rock, ArrakisBlocks.DESERT_ROCK.get());
        helper.setBlock(rock.above(), ArrakisBlocks.DEW_COLLECTOR.get());
        DewCollectorBlockEntity collector = helper.getBlockEntity(rock.above());
        collector.gather(0, 5000, 0);
        collector.gather(1000, 6000, 0);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), SAND);
        collector.gather(2000, 18000, 0);
        helper.assertBlockPresent(FarmBlocks.DAMP_SAND.get(), SAND);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jugPoursOnlyWhileSneaking(GameTestHelper helper) {
        helper.setBlock(SAND.below(), Blocks.STONE);
        helper.setBlock(SAND, ArrakisBlocks.DUNE_SAND.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack jug = WaterJugItem.withDrinks(ArrakisBlocks.WATER_JUG.toStack(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, jug);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, SAND));
        jug.useOn(context);
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), SAND);
        player.setShiftKeyDown(true);
        jug.useOn(context);
        helper.assertBlockPresent(FarmBlocks.DAMP_SAND.get(), SAND);
        jug.useOn(context);
        helper.assertTrue(WaterJugItem.drinks(jug) == 1, "wet sand took another drink");
        helper.succeed();
    }

    /** Freshly watered sand, seen for the first time at dusk. */
    private static DampSandBlockEntity plot(GameTestHelper helper) {
        helper.setBlock(SAND.below(), Blocks.STONE);
        helper.setBlock(SAND, ArrakisBlocks.DUNE_SAND.get());
        DampSandBlock.water(helper.getLevel(), helper.absolutePos(SAND));
        DampSandBlockEntity sand = helper.getBlockEntity(SAND);
        sand.pass(0, DewCollectorBlockEntity.DUSK, 0);
        return sand;
    }

    private static void sleep(DampSandBlockEntity sand, int nights) {
        sand.pass(0, 0, (long) nights * NIGHT);
    }

    /** Lets the thousand ticks around noon go by a few times. */
    private static void noon(DampSandBlockEntity sand, int times) {
        for (int i = 0; i < times && !sand.isRemoved(); i++) {
            sand.pass(0, 5500, NIGHT);
            sand.pass(1000, 6500, NIGHT);
        }
    }

    private static void use(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.getBlockState(pos).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, pos));
        helper.assertTrue(stack.isEmpty(), "nothing was used up");
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return new BlockHitResult(at.getCenter().add(0, 0.5, 0), Direction.UP, at, false);
    }
}
