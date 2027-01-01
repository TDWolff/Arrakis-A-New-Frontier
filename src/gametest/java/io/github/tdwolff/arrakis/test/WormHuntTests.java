package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.PassingWorms;
import io.github.tdwolff.arrakis.worm.SmashedDunes;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormBreach;
import io.github.tdwolff.arrakis.worm.WormEntity;
import io.github.tdwolff.arrakis.worm.WormHearing;
import io.github.tdwolff.arrakis.worm.WormSpawner;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WormHuntTests {
    private static final int LENGTH = 40;
    private static final int WIDTH = 16;

    @GameTest(template = "field", skyAccess = true)
    public static void wormReachesNoise(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        Vec3 goal = helper.absoluteVec(new Vec3(35, 2, 8));
        double furthest = travel(worm, goal);
        helper.assertTrue(furthest > goal.x - 1, "the worm stopped " + (goal.x - furthest) + " blocks short");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void passingWormLeavesEveryoneAlone(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(20, 2, 8));
        double start = worm.getX();
        worm.passBy(helper.absoluteVec(new Vec3(30, 2, 8)));
        int ticks = 0;
        for (; ticks < 1000 && !worm.isDiving(); ticks++) {
            worm.tick();
            helper.assertTrue(!worm.isGaping(), "it opened its mouth");
        }
        helper.assertTrue(cow.isAlive() && worm.getX() > cow.getX() + 5, "it did not pass");
        helper.assertTrue((worm.getX() - start) / ticks > WormAge.JUVENILE.speed * 1.5, "it is in no hurry");
        WormEntity scared = wormOn(helper, LENGTH);
        scared.passBy(helper.absoluteVec(new Vec3(30, 2, 8)));
        scared.scare();
        helper.assertTrue(scared.isDiving(), "noise does not scare it off");
        helper.succeed();
    }

    /** Before a charge everyone gets to see it: up, a look around, and down again. From below there is no such warning. */
    @GameTest(template = "field", skyAccess = true)
    public static void wormBreachesBeforeItCharges(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        double start = worm.getX();
        worm.strikeFromBelow(false);
        worm.headFor(helper.absoluteVec(new Vec3(35, 2, 8)));
        int warning = 0;
        for (int i = 0; i < 1000 && !worm.isCharging() && !worm.isDiving(); i++) {
            worm.tick();
            if (worm.isBreaching()) {
                warning++;
                helper.assertTrue(worm.getX() - start < 6, "it travelled while it stood upright");
            }
        }
        int expected = WormBreach.of(WormAge.JUVENILE).end();
        helper.assertTrue(worm.isCharging() && Math.abs(warning - expected) <= 1, "the warning took " + warning + " ticks");
        WormEntity sneaky = wormOn(helper, LENGTH);
        sneaky.strikeFromBelow(true);
        sneaky.headFor(helper.absoluteVec(new Vec3(35, 2, 8)));
        sneaky.tick();
        helper.assertTrue(!sneaky.isBreaching(), "a worm from below gave itself away");
        helper.succeed();
    }

    /** The head leads over the arch and the body follows it. Both ends stay in the sand, and the arch sinks bit by bit. */
    @GameTest(template = "field", skyAccess = true)
    public static void bodyFollowsTheHeadOverTheArch(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            WormBreach shape = WormBreach.of(age);
            Vec3 top = shape.arch(0).spot(shape.head(shape.topples()));
            Vec3 landed = shape.arch(0).spot(shape.head(shape.lands()));
            helper.assertTrue(top.y > 2, age + " does not stand up");
            helper.assertTrue(landed.y < 0.02 && landed.y > -0.3 && Math.abs(landed.x - shape.landing()) < 0.02, age + " lands at " + landed);
            double before = 0;
            for (int time = 1; time <= shape.gone(); time++) {
                double head = shape.head(time);
                helper.assertTrue(head >= before && head - before < 0.6, age + " jumps at " + time);
                before = head;
            }
            // Thrown up, and slowed by its own weight until it looks around. Then it falls faster and faster.
            helper.assertTrue(speed(shape, 1) > speed(shape, shape.rise() / 2) && speed(shape, shape.rise() / 2) > speed(shape, shape.rise() - 2), age + " does not slow down on its way up");
            helper.assertTrue(speed(shape, shape.lands() - 2) > speed(shape, (shape.topples() + shape.lands()) / 2), age + " does not speed up as it falls");
            double high = 10;
            for (int time = shape.lands(); time <= shape.gone(); time++) {
                WormBreach.Arch arch = shape.arch(time);
                helper.assertTrue(shape.headOn(arch, time) >= arch.length() - 0.01, age + " pulls its head back out");
                helper.assertTrue(arch.spot(0).y <= 0 && arch.spot(arch.length()).y <= 0.02, age + " leaves the sand");
                double middle = arch.spot(arch.length() / 2).y;
                helper.assertTrue(middle <= high && (high == 10 || high - middle < 0.35), age + " drops all at once");
                high = middle;
            }
            helper.assertTrue(high < -0.5, age + " still shows");
        }
        helper.succeed();
    }

    private static double speed(WormBreach shape, int time) {
        return shape.head(time + 1) - shape.head(time);
    }

    /** Someone too loud gets the worm that was passing, whatever its age, and not another one. */
    @GameTest(template = "field", skyAccess = true)
    public static void passingWormTurnsOnPrey(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(32, 2, 8)));
        worm.passBy(helper.absoluteVec(new Vec3(30, 2, 15)));
        worm.tick();
        helper.assertTrue(worm.isPassing(), "it stopped passing by itself");
        for (int i = 0; i < 19; i++) {
            WormHearing.dig(player, player.blockPosition());
        }
        worm.turnOn(player);
        helper.assertTrue(worm.isDiving(), "it did not go under first");
        for (int i = 0; i < 1000 && !worm.isCharging() && !worm.isRemoved(); i++) {
            worm.tick();
        }
        helper.assertTrue(!worm.isPassing() && worm.isCharging(), "it did not come for the player");
        helper.succeed();
    }

    /** About one a day, and never more than a day and a half apart. */
    @GameTest(template = "field", skyAccess = true)
    public static void oneWormPassesEachDay(GameTestHelper helper) {
        for (int seed = 0; seed < 50; seed++) {
            var random = RandomSource.create(seed);
            var worms = new PassingWorms();
            int time = 0;
            while (!worms.isDue(time, random)) {
                time += 20;
            }
            helper.assertTrue(time >= 12000 && time <= 36020, "the first came after " + time + " ticks");
        }
        var random = RandomSource.create(2);
        int old = 0;
        for (int i = 0; i < 10000; i++) {
            helper.assertTrue(PassingWorms.pick(random, false) != WormAge.GRANDFATHER, "the grandfather left the deep desert");
            old += PassingWorms.pick(random, true) == WormAge.GRANDFATHER ? 1 : 0;
        }
        helper.assertTrue(old > 100 && old < 300, "the grandfather passed " + old + " times in 10000");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void wormStopsAtRock(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, 24);
        double front = travel(worm, helper.absoluteVec(new Vec3(38, 2, 8)));
        double rock = helper.absoluteVec(new Vec3(24, 0, 0)).x;
        helper.assertTrue(worm.isDiving(), "the worm did not give up");
        helper.assertTrue(front > rock - 20, "the worm never set off");
        helper.assertTrue(front < rock, "the worm entered rock");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void chargingWormEatsWhatIsAhead(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        var prey = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(28, 2, 8));
        var bystander = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(28, 2, 14));
        worm.strikeFromBelow(false);
        travel(worm, helper.absoluteVec(new Vec3(28, 2, 8)));
        helper.assertTrue(worm.isCharging(), "the worm never charged");
        helper.assertTrue(!prey.isAlive(), "the worm missed what was ahead of it");
        helper.assertTrue(bystander.isAlive(), "the worm ate something beside it");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void onlyGrandfatherIgnoresBelow(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            WormEntity worm = wormOn(helper, LENGTH);
            worm.setAge(age);
            worm.strikeFromBelow(true);
            // Just before the place where it should go under.
            worm.headFor(worm.position().add(age.tunnel + WormEntity.NOSE * age.width + 1, 0, 0));
            worm.tick();
            helper.assertTrue(worm.isCharging() != age.comesFromBelow, age + " picked the wrong attack");
        }
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void chargeBreaksBuilds(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        helper.setBlock(new BlockPos(24, 2, 8), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(24, 3, 8), Blocks.GLASS);
        worm.strikeFromBelow(false);
        travel(worm, helper.absoluteVec(new Vec3(28, 2, 8)));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(24, 2, 8));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(24, 3, 8));
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), new BlockPos(24, 1, 8));
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void divingWormGoesUnderAndLeaves(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        travel(worm, helper.absoluteVec(new Vec3(35, 2, 8)));
        double last = worm.diveTravel(0);
        int ticks = 0;
        while (!worm.isRemoved() && ticks < 1000) {
            worm.tick();
            ticks++;
            helper.assertTrue(worm.diveTravel(0) >= last, "the body moved backwards");
            last = worm.diveTravel(0);
        }
        helper.assertTrue(last > WormEntity.BODY_LENGTH + WormEntity.NOSE, "the tail was still above ground");
        helper.assertTrue(Math.abs(ticks - WormAge.JUVENILE.diveTicks) <= 1, "the dive took " + ticks + " ticks");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void olderWormsAreRarer(GameTestHelper helper) {
        int[] near = countAges(0, false);
        int[] deep = countAges(1, true);
        helper.assertTrue(near[0] > near[1] && near[2] == 0, "wrong mix of ages near spawn");
        helper.assertTrue(deep[0] > deep[1] && deep[1] > deep[2], "wrong mix of ages in the deep desert");
        helper.assertTrue(deep[1] > near[1] * 2, "adults are not more common in the deep desert");
        helper.assertTrue(deep[2] > 400 && deep[2] < 600, "the grandfather came " + deep[2] + " times in 10000");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void adultsPeakFarFromSpawn(GameTestHelper helper) {
        var level = helper.getLevel();
        Vec3 spawn = level.getSharedSpawnPos().getCenter();
        double distance = ArrakisConfig.DEEP_DESERT_DISTANCE.get();
        helper.assertTrue(!(WormSpawner.remoteness(level, spawn.add(distance - 1, 0, 0)) >= 1), "too close to spawn");
        helper.assertTrue(WormSpawner.remoteness(level, spawn.add(distance + 1, 0, 0)) >= 1, "not far enough");
        helper.succeed();
    }

    private static int[] countAges(float remoteness, boolean grandfatherAllowed) {
        int[] counts = new int[WormAge.values().length];
        var random = RandomSource.create(1);
        for (int i = 0; i < 10000; i++) {
            counts[WormAge.pick(random, remoteness, grandfatherAllowed, 0).ordinal()]++;
        }
        return counts;
    }

    /** A wall of sand three blocks thick and ten high, with a cow on top. */
    @GameTest(template = "field", skyAccess = true)
    public static void wormGoesThroughThinDunes(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        wall(helper);
        var prey = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(28, 12, 8));
        worm.strikeFromBelow(false);
        worm.headFor(helper.absoluteVec(new Vec3(28, 2, 8)));
        double ground = helper.absoluteVec(new Vec3(0, 2, 0)).y;
        double highest = ground;
        for (int i = 0; i < 1000 && !worm.isDiving(); i++) {
            worm.tick();
            highest = Math.max(highest, worm.getY());
        }
        helper.assertTrue(worm.isCharging() && worm.getX() > helper.absoluteVec(new Vec3(28, 0, 0)).x, "the worm never got through");
        helper.assertTrue(highest < ground + 0.5, "the worm climbed " + (highest - ground) + " blocks");
        helper.assertTrue(!prey.isAlive(), "the cow was safe on top");
        helper.succeed();
    }

    /** You see the open mouth well before the charge, but nothing gives away a worm that will come from below. */
    @GameTest(template = "field", skyAccess = true)
    public static void mouthOpensLongBeforeTheCharge(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        worm.strikeFromBelow(false);
        worm.headFor(worm.position().add(60, 0, 0));
        worm.tick();
        helper.assertTrue(!worm.isGaping(), "it opened its mouth too far away");
        worm.headFor(helper.absoluteVec(new Vec3(35, 2, 8)));
        int warning = 0;
        for (int i = 0; i < 1000 && !worm.isCharging() && !worm.isDiving(); i++) {
            worm.tick();
            warning += worm.isGaping() && !worm.isCharging() ? 1 : 0;
        }
        helper.assertTrue(worm.isCharging() && warning >= 40, "its mouth was open for only " + warning + " ticks");
        WormEntity sneaky = wormOn(helper, LENGTH);
        sneaky.strikeFromBelow(true);
        sneaky.headFor(helper.absoluteVec(new Vec3(35, 2, 8)));
        sneaky.tick();
        helper.assertTrue(!sneaky.isDiving() && !sneaky.isGaping(), "a worm from below gave itself away");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void smashedDunesFillBackIn(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        wall(helper);
        worm.strikeFromBelow(false);
        travel(worm, helper.absoluteVec(new Vec3(35, 2, 8)));
        for (int x = 27; x < 30; x++) {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, 8));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 11, 8));
            helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), new BlockPos(x, 1, 8));
            helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), new BlockPos(x, 11, 1));
        }
        // Something built in the gap stays, and so does the space above it.
        helper.setBlock(new BlockPos(28, 4, 8), Blocks.OAK_PLANKS);
        var sleeper = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(27, 2, 8));
        var level = helper.getLevel();
        SmashedDunes dunes = SmashedDunes.load(SmashedDunes.of(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        dunes.fill(level, level.getGameTime());
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(27, 2, 8));
        // Gaps left by other tests, in land that is no longer loaded, stay open.
        for (int i = 0; i < 200; i++) {
            dunes.fill(level, level.getGameTime() + SmashedDunes.OPEN_TICKS);
        }
        for (int x = 27; x < 30; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 2; y < 12; y++) {
                    boolean built = x == 28 && z == 8 && y >= 4;
                    helper.assertBlockPresent(!built ? ArrakisBlocks.DUNE_SAND.get() : y == 4 ? Blocks.OAK_PLANKS : Blocks.AIR, new BlockPos(x, y, z));
                }
            }
        }
        helper.assertTrue(sleeper.isAlive() && sleeper.getY() >= helper.absolutePos(new BlockPos(0, 12, 0)).getY(), "the cow was buried");
        helper.succeed();
    }

    /** What a worm throws must vanish where it lands, not leave heaps of sand behind or hang in the air. */
    @GameTest(template = "field", skyAccess = true, timeoutTicks = 400)
    public static void thrownSandLeavesNothing(GameTestHelper helper) {
        var level = helper.getLevel();
        // Worms throw nothing towards land that is standing still, and how much of it is running depends on where the test was put.
        var woken = new ArrayList<ChunkPos>();
        ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(BlockPos.ZERO)), new ChunkPos(helper.absolutePos(new BlockPos(96, 0, WIDTH)))).forEach(chunk -> {
            if (level.setChunkForced(chunk.x, chunk.z, true)) {
                woken.add(chunk);
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (int x = 0; x <= 96; x += 8) {
                        helper.assertTrue(level.isPositionEntityTicking(helper.absolutePos(new BlockPos(x, 2, 8))), "the land is still asleep");
                    }
                })
                .thenExecute(() -> throwSand(helper))
                .thenExecute(() -> woken.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false)))
                .thenSucceed();
    }

    private static void throwSand(GameTestHelper helper) {
        var level = helper.getLevel();
        var field = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80);
        level.getEntitiesOfClass(FallingBlockEntity.class, field).forEach(FallingBlockEntity::discard);
        WormEntity worm = wormOn(helper, LENGTH);
        wall(helper);
        worm.strikeFromBelow(false);
        travel(worm, helper.absoluteVec(new Vec3(35, 2, 8)));
        var thrown = level.getEntitiesOfClass(FallingBlockEntity.class, field);
        helper.assertTrue(!thrown.isEmpty(), "the worm threw nothing");
        for (var block : thrown) {
            Vec3 from = block.position();
            for (int i = 0; i < 200 && block.isAlive(); i++) {
                block.tick();
            }
            helper.assertTrue(!block.isAlive(), "a block never landed");
            helper.assertTrue(block.position().subtract(from).horizontalDistance() < 40, "a block flew too far");
        }
        for (int x = 30; x < LENGTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, z));
            }
        }
    }

    /** Ordinary slopes and wide dunes are ridden over, so they must not be dug up. */
    @GameTest(template = "field", skyAccess = true)
    public static void gentleSlopesStayWhole(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        for (int x = 12; x < LENGTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 2; y < 2 + (x - 12) / 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), ArrakisBlocks.DUNE_SAND.get());
                }
            }
        }
        travel(worm, helper.absoluteVec(new Vec3(35, 7, 8)));
        for (int x = 12; x < 34; x++) {
            int top = 1 + (x - 12) / 4;
            helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), new BlockPos(x, top, 8));
        }
        helper.succeed();
    }

    /** Planks in the air don't keep worms out. High ones stay up, with whoever is on them. */
    @GameTest(template = "field", skyAccess = true)
    public static void wormPassesUnderHighWalkway(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        // As wide as the worm, so that a worm riding on top of it would show.
        for (int x = 18; x < 30; x++) {
            for (int z = 0; z < WIDTH; z++) {
                helper.setBlock(new BlockPos(x, 11, z), Blocks.OAK_PLANKS);
            }
        }
        var walker = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(28, 12, 8));
        worm.strikeFromBelow(false);
        worm.headFor(helper.absoluteVec(new Vec3(28, 2, 8)));
        double highest = worm.getY();
        for (int i = 0; i < 1000 && !worm.isDiving(); i++) {
            worm.tick();
            highest = Math.max(highest, worm.getY());
        }
        helper.assertTrue(worm.isCharging() && worm.getX() > walker.getX(), "the worm never passed");
        helper.assertTrue(highest < helper.absoluteVec(new Vec3(0, 2.5, 0)).y, "the worm climbed onto the walkway");
        helper.assertTrue(walker.isAlive(), "a worm far below ate the cow");
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(28, 11, 8));
        helper.succeed();
    }

    /** Low ones get smashed. */
    @GameTest(template = "field", skyAccess = true)
    public static void chargeSmashesLowWalkway(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        for (int z = 0; z < WIDTH; z++) {
            helper.setBlock(new BlockPos(28, 5, z), Blocks.OAK_PLANKS);
        }
        worm.strikeFromBelow(false);
        travel(worm, helper.absoluteVec(new Vec3(28, 2, 8)));
        helper.assertTrue(worm.isCharging() && worm.getX() > helper.absoluteVec(new Vec3(28, 0, 0)).x, "the worm never passed");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(28, 5, 8));
        helper.succeed();
    }

    /** Two layers of rock overhead still stop worms, as natural bridges do. */
    @GameTest(template = "field", skyAccess = true)
    public static void wormStopsAtRockBridge(GameTestHelper helper) {
        WormEntity worm = wormOn(helper, LENGTH);
        for (int z = 0; z < WIDTH; z++) {
            for (int y = 9; y < 11; y++) {
                helper.setBlock(new BlockPos(24, y, z), ArrakisBlocks.DESERT_ROCK.get());
            }
        }
        double front = travel(worm, helper.absoluteVec(new Vec3(38, 2, 8)));
        helper.assertTrue(worm.isDiving() && front < helper.absoluteVec(new Vec3(24, 0, 0)).x, "the worm went under the bridge");
        helper.succeed();
    }

    /** Sends worm after worm through random dunes, with old gaps only partly filled. In the end every block must be back. */
    @GameTest(template = "field", skyAccess = true)
    public static void everyGrainComesBack(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int round = 0; round < 6; round++) {
            var random = RandomSource.create(round);
            for (int x = 0; x < LENGTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    for (int y = 2; y < 14; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                    }
                }
            }
            wormOn(helper, LENGTH);
            for (int i = 0; i < 14; i++) {
                int x0 = 8 + random.nextInt(LENGTH - 10);
                int z0 = random.nextInt(WIDTH);
                int length = 1 + random.nextInt(9);
                int width = 1 + random.nextInt(9);
                int top = 3 + random.nextInt(9);
                Block sand = random.nextBoolean() ? ArrakisBlocks.DUNE_SAND.get() : Blocks.RED_SAND;
                for (int x = x0; x < Math.min(LENGTH, x0 + length); x++) {
                    for (int z = z0; z < Math.min(WIDTH, z0 + width); z++) {
                        for (int y = 2; y < top; y++) {
                            helper.setBlock(new BlockPos(x, y, z), sand);
                        }
                    }
                }
            }
            Map<BlockPos, BlockState> before = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, LENGTH - 1, 13, WIDTH - 1)) {
                before.put(pos.immutable(), helper.getBlockState(pos));
            }
            SmashedDunes dunes = SmashedDunes.of(level);
            int smashed = 0;
            for (int i = 0; i < 5; i++) {
                WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
                worm.setAge(random.nextInt(3) == 0 ? WormAge.ADULT : WormAge.JUVENILE);
                worm.setPos(helper.absoluteVec(new Vec3(2, 2, 5 + random.nextInt(7))));
                worm.strikeFromBelow(false);
                travel(worm, helper.absoluteVec(new Vec3(15 + random.nextInt(24), 2, 2 + random.nextInt(13))));
                smashed += (int) before.entrySet().stream().filter(entry -> helper.getBlockState(entry.getKey()) != entry.getValue()).count();
                for (int pass = random.nextInt(9); pass > 0; pass--) {
                    dunes.fill(level, level.getGameTime() + SmashedDunes.OPEN_TICKS);
                }
            }
            helper.assertTrue(smashed > 0, "round " + round + " smashed nothing");
            for (int pass = 0; pass < 200; pass++) {
                dunes.fill(level, level.getGameTime() + SmashedDunes.OPEN_TICKS);
            }
            int number = round;
            before.forEach((pos, state) -> helper.assertTrue(helper.getBlockState(pos) == state,
                    "round " + number + ": " + pos.toShortString() + " was " + state + ", now " + helper.getBlockState(pos)));
        }
        helper.succeed();
    }

    /** A wall of sand three blocks thick and ten high. */
    private static void wall(GameTestHelper helper) {
        for (int x = 27; x < 30; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 2; y < 12; y++) {
                    helper.setBlock(new BlockPos(x, y, z), ArrakisBlocks.DUNE_SAND.get());
                }
            }
        }
    }

    @GameTest(template = "field", skyAccess = true)
    public static void wormStillRidesOverWideDunes(GameTestHelper helper) {
        double[] ground = new double[200];
        for (int i = 0; i < ground.length; i++) {
            ground[i] = Math.max(0, 12 - Math.abs(i - 100) * 0.2);
        }
        double top = WormTerrain.ride(ground)[100];
        helper.assertTrue(top > 10 && top <= 12, "it rode at " + top + " over a dune 12 high");
        helper.succeed();
    }

    /** Lays sand up to a distance and rock beyond it, with a juvenile at the near end. */
    private static WormEntity wormOn(GameTestHelper helper, int sandLength) {
        for (int x = 0; x < LENGTH; x++) {
            Block block = x < sandLength ? ArrakisBlocks.DUNE_SAND.get() : ArrakisBlocks.DESERT_ROCK.get();
            for (int z = 0; z < WIDTH; z++) {
                helper.setBlock(new BlockPos(x, 0, z), ArrakisBlocks.DARK_DESERT_ROCK.get());
                helper.setBlock(new BlockPos(x, 1, z), block);
            }
        }
        WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), helper.getLevel());
        worm.setAge(WormAge.JUVENILE);
        worm.setPos(helper.absoluteVec(new Vec3(2, 2, 8)));
        return worm;
    }

    /** Runs a worm until it dives. Returns the furthest it got along the field. */
    private static double travel(WormEntity worm, Vec3 goal) {
        worm.headFor(goal);
        double furthest = worm.getX();
        for (int i = 0; i < 1000 && !worm.isDiving(); i++) {
            worm.tick();
            furthest = Math.max(furthest, worm.getX());
        }
        return furthest;
    }
}
