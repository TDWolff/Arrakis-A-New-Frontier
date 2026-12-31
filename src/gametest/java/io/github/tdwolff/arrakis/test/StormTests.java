package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StormTests {
    private static final int DAY = 24000;
    /** Blows from west to east. */
    private static final Sandstorm EASTWARD = new Sandstorm(1000, 50, -20, 0);

    @GameTest(template = "empty")
    public static void stormArrivesOnTimeAndPasses(GameTestHelper helper) {
        long hits = 1000 + Sandstorm.WARNING;
        helper.assertTrue(EASTWARD.strength(50, -20, hits - 1) == 0, "it came early");
        helper.assertTrue(EASTWARD.strength(50, 9000, hits + 100) == 1, "it is not as wide as the land");
        helper.assertTrue(EASTWARD.strength(50, -20, hits + Sandstorm.LASTS / 2) == 1, "it is weak in the middle");
        helper.assertTrue(EASTWARD.strength(50, -20, hits + Sandstorm.LASTS + 1) == 0, "it stayed too long");
        helper.assertTrue(EASTWARD.strength(-150, -20, hits - 200) > 0 && EASTWARD.strength(250, -20, hits + 200) == 0, "it moves the wrong way");
        helper.assertTrue(!EASTWARD.isOver(hits + Sandstorm.LASTS) && EASTWARD.isOver(hits + Sandstorm.LASTS + 800), "it does not end when it should");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wallsGiveShelterFromTheWindOnly(GameTestHelper helper) {
        var level = helper.getLevel();
        // High above the other tests, so nothing else is in the way.
        BlockPos at = helper.absolutePos(BlockPos.ZERO).above(150);
        Vec3 eye = at.getCenter();
        helper.assertTrue(!Sandstorms.isSheltered(level, EASTWARD, eye), "open air gives shelter");
        level.setBlockAndUpdate(at.east(2), Blocks.STONE.defaultBlockState());
        helper.assertTrue(!Sandstorms.isSheltered(level, EASTWARD, eye), "a wall on the wrong side gives shelter");
        level.setBlockAndUpdate(at.west(2), Blocks.GLASS.defaultBlockState());
        helper.assertTrue(Sandstorms.isSheltered(level, EASTWARD, eye), "a wall against the wind gives no shelter");
        level.removeBlock(at.east(2), false);
        level.removeBlock(at.west(2), false);
        helper.succeed();
    }

    /** Looks in every minute for a few thousand days. */
    @GameTest(template = "empty")
    public static void everyOtherChanceBringsAStorm(GameTestHelper helper) {
        var random = RandomSource.create(5);
        var storms = new Sandstorms();
        int days = 6000;
        int came = 0;
        long first = -1;
        for (long time = 0; time < (long) days * DAY; time += 1200) {
            if (storms.isDue(time, random)) {
                came++;
                first = first < 0 ? time : first;
            }
        }
        helper.assertTrue(first >= 2 * DAY, "the first came after " + first + " ticks");
        // A chance every 3 days, and half of them come to something.
        helper.assertTrue(came > 880 && came < 1120, came + " storms in " + days + " days");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planIsRemembered(GameTestHelper helper) {
        var random = RandomSource.create(9);
        var storms = new Sandstorms();
        storms.isDue(0, random);
        CompoundTag saved = storms.save(new CompoundTag(), helper.getLevel().registryAccess());
        CompoundTag again = Sandstorms.load(saved, helper.getLevel().registryAccess()).save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(saved.getLong("NextChance") >= 2 * DAY && saved.equals(again), "saved " + saved + " but loaded " + again);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyAWholeStillsuitKeepsSandOut(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (StillsuitItem.Kind kind : StillsuitItem.Kind.values()) {
            for (var item : ArrakisBlocks.SUITS) {
                if (item.get().kind == kind) {
                    player.setItemSlot(item.get().getEquipmentSlot(), item.toStack());
                }
            }
            helper.assertTrue(StillsuitItem.isSealedStillsuit(player) == (kind == StillsuitItem.Kind.STILLSUIT), kind + " is wrong");
        }
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        helper.assertTrue(!StillsuitItem.isSealedStillsuit(player), "bare feet are sealed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyArrakisHasStorms(GameTestHelper helper) {
        var stormy = helper.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Sandstorms.STORMY);
        helper.assertTrue(stormy.size() == 1 && stormy.get(0).is(Arrakis.id("arrakis")), "wrong stormy dimensions");
        helper.succeed();
    }
}
