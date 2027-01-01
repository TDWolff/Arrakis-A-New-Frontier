package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TentTests {
    /** Half a day in the shade costs 7½ half drops. The tent gets nine in ten of them, and gives them back. */
    @GameTest(template = "empty")
    public static void tentSavesWater(GameTestHelper helper) {
        Stilltent tent = pitch(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        tent.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getVehicle() == tent && Stilltent.around(player) == tent, "the player did not get in");
        var data = player.getData(ArrakisAttachments.THIRST);
        for (int i = 0; i < 12000; i++) {
            Thirst.tick(player, data);
        }
        helper.assertTrue(data.water() == 13 && data.heat() == 0, "the player has " + data.water() + " left");
        helper.assertTrue(tent.water() == 6, "the tent saved " + tent.water());
        helper.assertTrue(Stilltent.sip(player) == 6 && data.water() == 19 && tent.water() == 0, "the water did not come back");
        tent.catchWater(1000);
        helper.assertTrue(tent.water() == Stilltent.CAPACITY, "it holds " + tent.water());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tentIsForOne(GameTestHelper helper) {
        Stilltent tent = pitch(helper);
        Player first = helper.makeMockPlayer(GameType.SURVIVAL);
        Player second = helper.makeMockPlayer(GameType.SURVIVAL);
        tent.interact(first, InteractionHand.MAIN_HAND);
        tent.interact(second, InteractionHand.MAIN_HAND);
        helper.assertTrue(tent.hasPassenger(first) && !second.isPassenger(), "two people fit");
        second.setShiftKeyDown(true);
        tent.interact(second, InteractionHand.MAIN_HAND);
        helper.assertTrue(!tent.isRemoved(), "it was packed up around someone");
        Vec3 out = tent.getDismountLocationForPassenger(first);
        helper.assertTrue(!tent.getBoundingBox().intersects(first.getLocalBoundsForPose(first.getPose()).move(out)) && out.y < tent.getY() + 1,
                "getting out leads to " + out.subtract(tent.position()));
        first.stopRiding();
        tent.interact(second, InteractionHand.MAIN_HAND);
        helper.assertTrue(tent.isRemoved() && second.getInventory().contains(ArrakisBlocks.STILLTENT.toStack()), "it was not packed up");
        helper.succeed();
    }

    /** Minecraft only lets people sleep in beds. */
    @GameTest(template = "empty")
    public static void tentIsAsGoodAsABed(GameTestHelper helper) {
        Stilltent tent = pitch(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(tent.position().add(0, 0.7, 0));
        player.setSleepingPos(tent.blockPosition());
        helper.assertTrue(maySleepOn(player, Player.BedSleepingProblem.NOT_POSSIBLE_HERE), "the tent is no bed");
        helper.assertTrue(!maySleepOn(player, Player.BedSleepingProblem.NOT_POSSIBLE_NOW), "the day can be slept away");
        tent.discard();
        helper.assertTrue(!maySleepOn(player, Player.BedSleepingProblem.NOT_POSSIBLE_HERE), "sleeping goes on without the tent");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wormsSwallowTents(GameTestHelper helper) {
        Stilltent tent = pitch(helper);
        SinkholeEntity.swallow(helper.getLevel(), tent);
        helper.assertTrue(tent.isRemoved(), "the worm left the tent alone");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, tent.getBoundingBox().inflate(2)).isEmpty(), "the worm gave it back");
        helper.succeed();
    }

    private static boolean maySleepOn(Player player, Player.BedSleepingProblem problem) {
        var event = new CanContinueSleepingEvent(player, problem);
        Stilltent.onContinueSleeping(event);
        return event.mayContinueSleeping();
    }

    /** On a wide floor high above the other tests. */
    private static Stilltent pitch(GameTestHelper helper) {
        BlockPos floor = helper.absolutePos(new BlockPos(1, 170, 1));
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 0, 3))) {
            helper.getLevel().setBlockAndUpdate(pos, ArrakisBlocks.DESERT_ROCK.get().defaultBlockState());
        }
        var tent = new Stilltent(ArrakisEntities.STILLTENT.get(), helper.getLevel());
        tent.moveTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 0);
        helper.getLevel().addFreshEntity(tent);
        return tent;
    }
}
