package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NatureTests {
    private static final BlockPos MIDDLE = new BlockPos(1, 2, 1);

    @GameTest(template = "empty")
    public static void bushGivesThreeThingsAtMost(GameTestHelper helper) {
        var mixes = new HashSet<String>();
        for (int i = 0; i < 1000; i++) {
            int fibre = 0;
            int sticks = 0;
            for (ItemStack drop : Block.getDrops(ArrakisBlocks.SCRUB_BUSH.get().defaultBlockState(), helper.getLevel(), helper.absolutePos(MIDDLE), null)) {
                fibre += drop.is(ArrakisBlocks.DESERT_FIBRE) ? drop.getCount() : 0;
                sticks += drop.is(Items.STICK) ? drop.getCount() : 0;
            }
            helper.assertTrue(fibre <= 2 && sticks <= 2 && fibre + sticks >= 2 && fibre + sticks <= 3, fibre + " fibre and " + sticks + " sticks");
            mixes.add(fibre + "-" + sticks);
        }
        helper.assertTrue(mixes.size() == 5, "only these mixes came up: " + mixes);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bushGrowsOnSandOnly(GameTestHelper helper) {
        var bush = ArrakisBlocks.SCRUB_BUSH.get().defaultBlockState();
        helper.setBlock(MIDDLE.below(2), Blocks.STONE);
        helper.setBlock(MIDDLE.below(), ArrakisBlocks.DUNE_SAND.get());
        helper.assertTrue(bush.canSurvive(helper.getLevel(), helper.absolutePos(MIDDLE)), "it does not grow on sand");
        helper.setBlock(MIDDLE.below(), ArrakisBlocks.DESERT_ROCK.get());
        helper.assertTrue(!bush.canSurvive(helper.getLevel(), helper.absolutePos(MIDDLE)), "it grows on rock");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void firstRecipesWork(GameTestHelper helper) {
        Item fibre = ArrakisBlocks.DESERT_FIBRE.get();
        assertMakes(helper, ArrakisBlocks.WATER_JUG, 2, fibre, Items.LEATHER, Items.LEATHER, fibre);
        assertMakes(helper, Items.CRAFTING_TABLE, 2, fibre, fibre, Items.STICK, Items.STICK);
        assertMakes(helper, ArrakisBlocks.DEW_COLLECTOR, 3, fibre, fibre, fibre, Items.STICK, null, Items.STICK, Items.STICK, Items.STICK, Items.STICK);
        assertMakes(helper, ArrakisBlocks.SUITS.get(0), 3, fibre, fibre, fibre, Items.LEATHER, null, Items.LEATHER);
        assertMakes(helper, ArrakisBlocks.SUITS.get(1), 3, Items.LEATHER, null, Items.LEATHER, fibre, Items.LEATHER, fibre, fibre, fibre, fibre);
        assertMakes(helper, ArrakisBlocks.SUITS.get(2), 3, fibre, Items.LEATHER, fibre, Items.LEATHER, null, Items.LEATHER, fibre, null, fibre);
        assertMakes(helper, ArrakisBlocks.SUITS.get(3), 3, Items.LEATHER, null, Items.LEATHER, fibre, null, fibre);
        assertMakes(helper, ArrakisGear.THATCH_BED_ITEM, 2, fibre, fibre, fibre, fibre, fibre, fibre);
        ItemLike stone = ArrakisBlocks.LOOSE_STONE;
        assertMakes(helper, ArrakisGear.STONE_PICK, 3, stone, stone, stone, fibre, Items.STICK, null, null, Items.STICK, null);
        helper.succeed();
    }

    private static void assertMakes(GameTestHelper helper, ItemLike result, int width, ItemLike... items) {
        List<ItemStack> grid = new ArrayList<>();
        for (ItemLike item : items) {
            grid.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        var input = CraftingInput.of(width, items.length / width, grid);
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, helper.getLevel().registryAccess()).is(result.asItem()),
                "the recipe for " + result.asItem() + " does not work");
    }

    @GameTest(template = "empty")
    public static void mouseIsBetterCooked(GameTestHelper helper) {
        ItemStack raw = new ItemStack(ArrakisBlocks.RAW_MOUSE.get());
        ItemStack cooked = new ItemStack(ArrakisBlocks.COOKED_MOUSE.get());
        helper.assertTrue(raw.getFoodProperties(null).nutrition() == 1, "raw mouse is not half a drumstick");
        helper.assertTrue(cooked.getFoodProperties(null).nutrition() == 3, "cooked mouse is not one and a half drumsticks");
        var level = helper.getLevel();
        for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
            var recipe = level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(raw), level);
            helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(level.registryAccess()).is(cooked.getItem()), "it cannot be cooked by " + type);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mouseGivesLeather(GameTestHelper helper) {
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        var mouse = helper.spawnWithNoFreeWill(ArrakisEntities.DESERT_MOUSE.get(), MIDDLE);
        mouse.hurt(helper.getLevel().damageSources().generic(), 100);
        int leather = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(2))) {
            leather += item.getItem().is(Items.LEATHER) ? item.getItem().getCount() : 0;
        }
        helper.assertTrue(leather == 1 || leather == 2, "it gave " + leather + " leather");
        helper.succeed();
    }
}
