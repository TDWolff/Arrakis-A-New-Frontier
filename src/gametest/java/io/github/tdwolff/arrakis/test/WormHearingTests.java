package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.worm.WormHearing;
import io.github.tdwolff.arrakis.worm.WormNoise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WormHearingTests {
    /** Vanilla speeds in blocks per tick. */
    private static final double SPRINT = 5.612 / 20;
    private static final double WALK = 4.317 / 20;
    private static final double SNEAK = 1.295 / 20;

    @GameTest(template = "empty")
    public static void sprintingCallsWorm(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        player.setSprinting(true);
        int ticks = ticksUntilHeard(helper, player, SPRINT, 2000);
        helper.assertTrue(ticks > 200 && ticks < 340, "sprinting was heard after " + ticks + " ticks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void walkingTakesLonger(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        int ticks = ticksUntilHeard(helper, player, WALK, 2000);
        helper.assertTrue(ticks > 800 && ticks < 1300, "walking was heard after " + ticks + " ticks");
        helper.succeed();
    }

    /** Twice as loud on foot. Sneaking is 1.7 times as loud as it is elsewhere, which is still next to nothing. */
    @GameTest(template = "empty")
    public static void drumSandBooms(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand(), ArrakisBlocks.DRUM_SAND.get());
        player.setSprinting(true);
        int ticks = ticksUntilHeard(helper, player, SPRINT, 2000);
        helper.assertTrue(ticks > 100 && ticks < 150, "sprinting was heard after " + ticks + " ticks");
        Player sneaky = playerOn(helper, GameType.SURVIVAL, sand(), ArrakisBlocks.DRUM_SAND.get());
        sneaky.setShiftKeyDown(true);
        assertSilent(helper, sneaky, SNEAK);
    }

    @GameTest(template = "empty")
    public static void sneakingIsSilent(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        player.setShiftKeyDown(true);
        assertSilent(helper, player, SNEAK);
    }

    @GameTest(template = "empty")
    public static void rockIsSilent(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand(), ArrakisBlocks.DESERT_ROCK.get(), ArrakisBlocks.DARK_DESERT_ROCK.get());
        player.setSprinting(true);
        assertSilent(helper, player, SPRINT);
    }

    @GameTest(template = "empty")
    public static void oneLayerOfRockIsHeard(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand(), ArrakisBlocks.DESERT_ROCK.get());
        player.setSprinting(true);
        helper.assertTrue(ticksUntilHeard(helper, player, SPRINT, 400) < 400, "one layer of rock hid the player");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void floorsOnSandAreHeard(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand(), Blocks.OAK_PLANKS, Blocks.COBBLESTONE);
        player.setSprinting(true);
        helper.assertTrue(ticksUntilHeard(helper, player, SPRINT, 400) < 400, "a floor on sand hid the player");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void creativeIsSilent(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.CREATIVE, sand());
        player.setSprinting(true);
        assertSilent(helper, player, SPRINT);
    }

    @GameTest(template = "empty")
    public static void teleportingIsSilent(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        WormHearing.listen(player);
        player.setPos(player.position().add(12, 0, 0));
        WormHearing.listen(player);
        helper.assertTrue(noise(player).level() == 0, "teleporting made noise");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void standingStillLosesWorm(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        player.setSprinting(true);
        ticksUntilHeard(helper, player, SPRINT, 400);
        int ticks = 0;
        while (noise(player).heard() && ticks < 2000) {
            WormHearing.listen(player);
            ticks++;
        }
        helper.assertTrue(ticks > 900 && ticks < 970, "the worm lost a still player after " + ticks + " ticks");
        helper.succeed();
    }

    /** Each chance comes up once on the way to the limit, and again only after going quiet. */
    @GameTest(template = "empty")
    public static void chancesComeUpOnce(GameTestHelper helper) {
        Player player = playerOn(helper, GameType.SURVIVAL, sand());
        player.setSprinting(true);
        helper.assertTrue(chances(player, true).equals(List.of(50, 75)), "the wrong chances came up");
        helper.assertTrue(noise(player).heard(), "nothing heard the player at the limit");
        helper.assertTrue(chances(player, false).isEmpty(), "a chance came up while standing still");
        helper.assertTrue(chances(player, true).equals(List.of(50, 75)), "they did not come up again");
        helper.assertTrue(Math.abs(WormHearing.chanceAt(50, false) - 0.1) < 1e-9 && Math.abs(WormHearing.chanceAt(75, false) - 0.5) < 1e-9
                && Math.abs(WormHearing.chanceAt(50, true) - 0.15) < 1e-9 && Math.abs(WormHearing.chanceAt(75, true) - 0.75) < 1e-9, "wrong odds");
        helper.succeed();
    }

    /** Sprints until heard, or stands still until lost, and lists the chances that come up. */
    private static List<Integer> chances(Player player, boolean sprinting) {
        var all = new ArrayList<Integer>();
        Vec3 start = player.position();
        for (int tick = 0; tick < 2000 && noise(player).heard() != sprinting; tick++) {
            player.setPos(start.add(sprinting && tick % 2 == 0 ? SPRINT : 0, 0, 0));
            WormHearing.listen(player);
            int chance = noise(player).newChance();
            if (chance > 0) {
                all.add(chance);
            }
        }
        player.setPos(start);
        return all;
    }

    @GameTest(template = "empty")
    public static void arrakisIsWormTerritory(GameTestHelper helper) {
        var types = helper.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE);
        var territory = types.getOrThrow(WormHearing.WORM_TERRITORY);
        helper.assertTrue(territory.size() == 1 && territory.get(0).is(Arrakis.id("arrakis")), "wrong worm territory");
        helper.succeed();
    }

    private static Block sand() {
        return ArrakisBlocks.DUNE_SAND.get();
    }

    /** Stands a player on a column of blocks, listed from the bottom up. */
    private static Player playerOn(GameTestHelper helper, GameType mode, Block... column) {
        for (int x = 1; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 1), Blocks.STONE);
            for (int y = 0; y < column.length; y++) {
                helper.setBlock(new BlockPos(x, y + 2, 1), column[y]);
            }
        }
        Player player = helper.makeMockPlayer(mode);
        player.setPos(helper.absoluteVec(new Vec3(2.5, column.length + 2, 1.5)));
        player.setOnGround(true);
        return player;
    }

    private static WormNoise noise(Player player) {
        return player.getData(ArrakisAttachments.WORM_NOISE);
    }

    /** Paces back and forth at a speed until a worm hears it. */
    private static int ticksUntilHeard(GameTestHelper helper, Player player, double speed, int limit) {
        Vec3 start = player.position();
        for (int tick = 0; tick < limit; tick++) {
            player.setPos(start.add(tick % 2 == 0 ? 0 : speed, 0, 0));
            WormHearing.listen(player);
            if (noise(player).heard()) {
                return tick;
            }
        }
        return limit;
    }

    private static void assertSilent(GameTestHelper helper, Player player, double speed) {
        ticksUntilHeard(helper, player, speed, 1200);
        helper.assertTrue(noise(player).level() < 1, "noise reached " + noise(player).level());
        helper.succeed();
    }
}
