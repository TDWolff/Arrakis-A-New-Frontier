package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.SinkholeShape;
import io.github.tdwolff.arrakis.worm.SmashedDunes;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SinkholeTests {
    private static final int SIZE = 17;
    private static final int SURFACE = 18;
    private static final BlockPos CENTRE = new BlockPos(8, SURFACE, 8);
    private static final SinkholeShape SHAPE = SinkholeShape.of(WormAge.JUVENILE);

    @GameTest(template = "pit", skyAccess = true)
    public static void sandGoesBackExactly(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        SinkholeEntity hole = open(helper);
        run(hole, SHAPE.closeAt());
        helper.assertBlockPresent(Blocks.AIR, CENTRE.below(9));
        helper.assertTrue(helper.getBlockState(new BlockPos(8, SURFACE, 1)).is(ArrakisBlocks.DUNE_SAND.get()), "the hole is too wide");
        run(hole, SHAPE.end());
        helper.assertTrue(hole.isRemoved(), "the sinkhole never closed");
        assertSame(helper, before);
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void removingItHealsTheGround(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        SinkholeEntity hole = open(helper);
        run(hole, SHAPE.openAt());
        hole.kill();
        assertSame(helper, before);
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void reloadingHealsTheGround(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        SinkholeEntity hole = open(helper);
        run(hole, SHAPE.openAt());
        CompoundTag saved = new CompoundTag();
        hole.saveWithoutId(saved);
        // Forget the first one without letting it clean up, as closing the world would.
        hole.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        SinkholeEntity loaded = new SinkholeEntity(ArrakisEntities.SINKHOLE.get(), helper.getLevel());
        loaded.load(saved);
        helper.assertBlockPresent(Blocks.AIR, CENTRE.below(5));
        run(loaded, SHAPE.end());
        assertSame(helper, before);
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void rockIsNeverTaken(GameTestHelper helper) {
        pit(helper, 14);
        SinkholeEntity hole = open(helper);
        helper.assertTrue(hole != null, "no room was found beside the rock");
        for (int tick = 0; tick < SHAPE.closedAt(); tick++) {
            hole.tick();
        }
        for (int x = 14; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                helper.assertBlockPresent(ArrakisBlocks.DESERT_ROCK.get(), new BlockPos(x, SURFACE, z));
            }
        }
        hole.kill();
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void noSinkholeOnRock(GameTestHelper helper) {
        pit(helper, 0);
        helper.assertTrue(open(helper) == null, "a sinkhole opened in rock");
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void huntingWormOpensOne(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), helper.getLevel());
        worm.setAge(WormAge.JUVENILE);
        worm.setPos(helper.absoluteVec(new Vec3(1, SURFACE + 1, 8.5)));
        worm.strikeFromBelow(true);
        worm.headFor(helper.absoluteVec(new Vec3(8.5, SURFACE + 1, 8.5)));
        worm.tick();
        helper.assertTrue(worm.isDiving(), "the worm did not go under");
        helper.assertTrue(holesNear(helper).isEmpty(), "the sinkhole opened before the worm got there");
        for (int i = 0; i < WormEntity.tunnelTicks(WormAge.JUVENILE); i++) {
            worm.tick();
        }
        var holes = holesNear(helper);
        helper.assertTrue(holes.size() == 1, "the worm did not feed");
        holes.getFirst().kill();
        assertSame(helper, before);
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void buildsBreak(GameTestHelper helper) {
        pit(helper, SIZE);
        helper.setBlock(CENTRE.above(), Blocks.OAK_PLANKS);
        helper.setBlock(CENTRE.above(2), Blocks.GLASS);
        SinkholeEntity hole = open(helper);
        run(hole, SHAPE.end());
        helper.assertBlockPresent(Blocks.AIR, CENTRE.above());
        helper.assertBlockPresent(Blocks.AIR, CENTRE.above(2));
        helper.assertBlockPresent(ArrakisBlocks.DUNE_SAND.get(), CENTRE);
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true, timeoutTicks = 500)
    public static void mobsAndItemsAreSwallowed(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, CENTRE.above());
        ItemEntity item = helper.spawnItem(Items.DIAMOND, 6.5F, SURFACE + 1, 8.5F);
        open(helper);
        helper.runAfterDelay(SHAPE.end() + 5, () -> {
            helper.assertTrue(!cow.isAlive(), "the cow survived");
            helper.assertTrue(!item.isAlive(), "the diamond survived");
            helper.assertTrue(itemsNear(helper) == 0, "something was dropped");
            assertSame(helper, before);
            helper.succeed();
        });
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void swallowedPlayerLosesEverything(GameTestHelper helper) {
        pit(helper, SIZE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(8.5, SURFACE + 1, 8.5)));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        SinkholeEntity.swallow(helper.getLevel(), player);
        helper.assertTrue(player.isDeadOrDying(), "the player survived");
        helper.assertTrue(player.getInventory().isEmpty(), "the player kept items");
        helper.assertTrue(itemsNear(helper) == 0, "items were dropped");
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void creativePlayerIsSafe(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        SinkholeEntity.swallow(helper.getLevel(), player);
        helper.assertTrue(player.isAlive(), "a creative player was swallowed");
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void bodyIsGoneBeforeTheSandOpens(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            helper.assertTrue(WormEntity.tunnelTicks(age) + SinkholeShape.of(age).escape() > age.diveTicks, age + " is still above ground");
        }
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void sandTouchesTheMouth(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            SinkholeShape shape = SinkholeShape.of(age);
            int reach = (int) shape.radius();
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    double distance = Math.sqrt(x * x + z * z);
                    int depth = shape.depthAt(distance, 0, shape.openAt());
                    if (distance >= shape.shaftRadius()) {
                        helper.assertTrue(depth <= shape.ledge(), age + " has a gap " + distance + " from the middle");
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void mouthLiesStillThenOnlySinks(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            SinkholeShape shape = SinkholeShape.of(age);
            for (int time = 1; time <= shape.end(); time++) {
                double moved = shape.mouthDepth(time) - shape.mouthDepth(time - 1);
                helper.assertTrue(time <= shape.closeAt() ? moved == 0 : moved >= 0, "the mouth moved by " + moved + " at " + time);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "pit", skyAccess = true)
    public static void trembleStaysSmall(GameTestHelper helper) {
        for (WormAge age : WormAge.values()) {
            SinkholeShape shape = SinkholeShape.of(age);
            for (int time = 0; time < shape.escape(); time++) {
                for (double distance = 0; distance < shape.radius(); distance += 0.5) {
                    int pixels = shape.trembleAt(distance, distance, time);
                    helper.assertTrue(pixels >= 0 && pixels <= 4, "the ground moved " + pixels + " pixels");
                    helper.assertTrue(time > shape.trembleEnd() || shape.depthAt(distance, 0, time) == 0, "blocks moved during the warning");
                }
            }
        }
        helper.succeed();
    }

    /** Fills the test area with sand up to some x and rock beyond, with odd blocks mixed in. Returns every block. */
    /** A sinkhole opens where a worm has just smashed a dune, and the dune comes due while the hole is still open. */
    @GameTest(template = "pit", skyAccess = true)
    public static void sinkholeUnderASmashedDune(GameTestHelper helper) {
        var before = pit(helper, SIZE);
        for (int x = 9; x < 12; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int y = SURFACE + 1; y < SURFACE + 8; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    helper.setBlock(pos, ArrakisBlocks.DUNE_SAND.get());
                    before.put(pos, helper.getBlockState(pos));
                }
            }
        }
        var level = helper.getLevel();
        WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
        worm.setAge(WormAge.JUVENILE);
        worm.setPos(helper.absoluteVec(new Vec3(1, SURFACE + 1, 8.5)));
        worm.strikeFromBelow(false);
        worm.headFor(helper.absoluteVec(new Vec3(11, SURFACE + 1, 8.5)));
        for (int i = 0; i < 200 && !worm.isDiving(); i++) {
            worm.tick();
        }
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(10, SURFACE + 1, 8));
        SinkholeEntity hole = open(helper);
        SmashedDunes dunes = SmashedDunes.of(level);
        long due = level.getGameTime() + SmashedDunes.OPEN_TICKS;
        while (!hole.isRemoved()) {
            hole.tick();
            dunes.fill(level, due);
        }
        for (int i = 0; i < 100; i++) {
            dunes.fill(level, due);
        }
        assertSame(helper, before);
        helper.succeed();
    }

    private static Map<BlockPos, BlockState> pit(GameTestHelper helper, int sandLength) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int y = 0; y <= SURFACE; y++) {
                    BlockState state = y == 0 || x >= sandLength ? ArrakisBlocks.DESERT_ROCK.get().defaultBlockState()
                            : (x * 7 + y * 3 + z * 5) % 11 == 0 ? Blocks.RED_SAND.defaultBlockState()
                            : ArrakisBlocks.DUNE_SAND.get().defaultBlockState();
                    BlockPos pos = new BlockPos(x, y, z);
                    helper.setBlock(pos, state);
                    blocks.put(pos, state);
                }
            }
        }
        return blocks;
    }

    private static java.util.List<SinkholeEntity> holesNear(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(SinkholeEntity.class, new AABB(helper.absolutePos(CENTRE)).inflate(4));
    }

    private static SinkholeEntity open(GameTestHelper helper) {
        return SinkholeEntity.open(helper.getLevel(), helper.absoluteVec(new Vec3(8.5, SURFACE + 1, 8.5)), WormAge.JUVENILE);
    }

    private static void run(SinkholeEntity hole, int until) {
        while (hole.time(0) < until && !hole.isRemoved()) {
            hole.tick();
        }
    }

    private static void assertSame(GameTestHelper helper, Map<BlockPos, BlockState> before) {
        before.forEach((pos, state) -> helper.assertTrue(helper.getBlockState(pos) == state,
                "block changed at " + pos.toShortString() + ": " + helper.getBlockState(pos)));
    }

    private static int itemsNear(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(CENTRE)).inflate(14)).size();
    }
}
