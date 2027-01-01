package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.spice.BlowHarm;
import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.spice.SpiceBlows;
import io.github.tdwolff.arrakis.spice.SpiceFields;
import io.github.tdwolff.arrakis.spice.SpiceSize;
import io.github.tdwolff.arrakis.water.SleptNights;
import io.github.tdwolff.arrakis.worm.WormHearing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpiceTests {
    private static final int MINUTE = 60 * 20;
    private static final int RADIUS = 2;

    @GameTest(template = "empty")
    public static void rumblingBuildsUp(GameTestHelper helper) {
        var blow = new SpiceBlow(1000, 1000 + SpiceBlow.BUILDS, 0, 0, 10, SpiceSize.MEDIUM);
        double early = 0;
        double late = 0;
        int quiet = 0;
        for (int tick = 0; tick < SpiceBlow.BUILDS; tick++) {
            double rumble = blow.rumble(1000 + tick);
            helper.assertTrue(rumble >= 0 && rumble <= 1, "it shakes by " + rumble);
            if (tick < SpiceBlow.BUILDS / 2) {
                early += rumble;
            } else {
                late += rumble;
            }
            quiet += rumble == 0 ? 1 : 0;
        }
        helper.assertTrue(late > early * 1.5, "it does not build up: " + early + " then " + late);
        helper.assertTrue(quiet > MINUTE / 2, "it never pauses");
        helper.assertTrue(blow.rumble(blow.burst()) == 0 && blow.hasBurst(blow.burst()), "it does not go off");
        helper.assertTrue(!blow.isOver(blow.burst() + 1) && blow.isOver(blow.burst() + SpiceSize.MEDIUM.plumeTicks), "the plume does not end");
        helper.succeed();
    }

    /** The first burst comes 8 to 10 minutes into the world, 5 of which are the rumbling. */
    @GameTest(template = "empty")
    public static void blowsWaitTheirTurn(GameTestHelper helper) {
        for (int seed = 0; seed < 50; seed++) {
            var random = RandomSource.create(seed);
            var blows = new SpiceBlows();
            long time = 0;
            while (!blows.isDue(time, random)) {
                time += 20;
            }
            helper.assertTrue(time >= 3 * MINUTE && time <= 5 * MINUTE + 20, "the ground stirred after " + time + " ticks");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void largeBlowsStayInTheDeepDesert(GameTestHelper helper) {
        var random = RandomSource.create(8);
        int[] open = new int[3];
        int[] deep = new int[3];
        for (int i = 0; i < 10000; i++) {
            open[SpiceSize.pick(random, false).ordinal()]++;
            deep[SpiceSize.pick(random, true).ordinal()]++;
        }
        helper.assertTrue(open[2] == 0 && deep[2] > 3500 && deep[2] < 4500, open[2] + " large outside and " + deep[2] + " inside");
        helper.assertTrue(open[1] > 900 && open[1] < 1500 && deep[1] > 900 && deep[1] < 1500, open[1] + " and " + deep[1] + " mediums");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nextBlowIsRemembered(GameTestHelper helper) {
        var blows = new SpiceBlows();
        blows.isDue(0, RandomSource.create(3));
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = blows.save(new CompoundTag(), registries);
        CompoundTag again = SpiceBlows.load(saved, registries).save(new CompoundTag(), registries);
        helper.assertTrue(saved.getLong("Next") > 0 && saved.equals(again), "saved " + saved + " but loaded " + again);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spiceSinksAwayAfterTwoDays(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos middle = ground(helper, ArrakisBlocks.DUNE_SAND.get());
        var fields = new SpiceFields();
        int laid = fields.lay(level, blow(level.getGameTime(), middle));
        helper.assertTrue(laid > 0 && count(helper, middle, SpiceBlocks.SPICE_SAND.get()) == laid, "laid " + laid);
        var registries = level.registryAccess();
        fields = SpiceFields.load(fields.save(new CompoundTag(), registries), registries);
        long gone = level.getGameTime() + SleptNights.of(level).ticks() + SpiceFields.LASTS;
        fields.fade(level, gone - 1);
        helper.assertTrue(count(helper, middle, SpiceBlocks.SPICE_SAND.get()) == laid, "it went too soon");
        fields.fade(level, gone);
        helper.assertTrue(count(helper, middle, ArrakisBlocks.DUNE_SAND.get()) == 25, "spice is left");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rockStaysRock(GameTestHelper helper) {
        BlockPos middle = ground(helper, ArrakisBlocks.DESERT_ROCK.get());
        int laid = new SpiceFields().lay(helper.getLevel(), blow(helper.getLevel().getGameTime(), middle));
        helper.assertTrue(laid == 0, "rock turned into spice");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingSurvivesABlow(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos middle = ground(helper, ArrakisBlocks.DUNE_SAND.get());
        var pig = EntityType.PIG.create(level);
        pig.setPos(middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 0.5);
        level.addFreshEntity(pig);
        BlowHarm.strike(level, blow(level.getGameTime(), middle));
        helper.assertTrue(pig.isDeadOrDying(), "the pig lived");
        helper.succeed();
    }

    /** Straight after a blow steps are no louder than on sand. Spice from long ago is twice as loud. */
    @GameTest(template = "empty", timeoutTicks = SpiceFields.MOST_CALM + 100)
    public static void spiceIsLoudAfterAWhile(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos middle = ground(helper, ArrakisBlocks.DUNE_SAND.get());
        double sand = stepNoise(helper, middle);
        SpiceFields.of(level).lay(level, blow(level.getGameTime(), middle));
        level.setBlockAndUpdate(middle, SpiceBlocks.SPICE_SAND.get().defaultBlockState());
        double fresh = stepNoise(helper, middle);
        helper.assertTrue(sand > 0 && Math.abs(fresh - sand) < 0.01, "fresh spice: " + fresh + ", sand: " + sand);
        helper.runAfterDelay(SpiceFields.MOST_CALM + 1, () -> {
            double old = stepNoise(helper, middle);
            // The same noise fades meanwhile, so it comes to a little more than twice as much.
            helper.assertTrue(old > sand * 1.95 && old < sand * 2.5, "old spice: " + old + ", sand: " + sand);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void diggingSpiceIsHeard(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 18; i++) {
            WormHearing.dig(player, helper.absolutePos(BlockPos.ZERO));
        }
        var noise = player.getData(ArrakisAttachments.WORM_NOISE);
        helper.assertTrue(Math.abs(noise.level() - 99) < 0.01 && !noise.heard(), "18 blocks made " + noise.level());
        WormHearing.dig(player, helper.absolutePos(BlockPos.ZERO));
        helper.assertTrue(noise.heard(), "no worm heard the 19th");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyArrakisHasSpice(GameTestHelper helper) {
        var spicy = helper.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(SpiceBlows.SPICY);
        helper.assertTrue(spicy.size() == 1 && spicy.get(0).is(Arrakis.id("arrakis")), "wrong dimensions with spice");
        helper.succeed();
    }

    private static SpiceBlow blow(long burst, BlockPos middle) {
        return new SpiceBlow(burst - 1, burst, middle.getX(), middle.getZ(), RADIUS, SpiceSize.SMALL);
    }

    /** A floor high above the other tests, five blocks across. Returns the middle of its top. */
    private static BlockPos ground(GameTestHelper helper, Block top) {
        BlockPos middle = helper.absolutePos(new BlockPos(1, 120, 1));
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-RADIUS, 0, -RADIUS), middle.offset(RADIUS, 0, RADIUS))) {
            helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(pos, top.defaultBlockState());
        }
        return middle;
    }

    private static int count(GameTestHelper helper, BlockPos middle, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-RADIUS, 0, -RADIUS), middle.offset(RADIUS, 0, RADIUS))) {
            count += helper.getLevel().getBlockState(pos).is(block) ? 1 : 0;
        }
        return count;
    }

    /** The noise of one long step on the middle of a floor. */
    private static double stepNoise(GameTestHelper helper, BlockPos middle) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setSprinting(true);
        player.setPos(middle.getX() + 0.2, middle.getY() + 1, middle.getZ() + 0.5);
        player.setOnGround(true);
        WormHearing.listen(player);
        player.setPos(middle.getX() + 0.8, middle.getY() + 1, middle.getZ() + 0.5);
        WormHearing.listen(player);
        return player.getData(ArrakisAttachments.WORM_NOISE).level();
    }
}
