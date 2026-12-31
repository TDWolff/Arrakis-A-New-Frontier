package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.gear.ThatchBedBlock;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Minecraft lays every sleeper at the height of its own beds. On a thatch bed they are drawn lower, so that nobody floats. */
final class ThatchBedSleeper {
    /** How much higher Minecraft's beds are, in blocks. */
    private static final double LOWER = (9 - ThatchBedBlock.HEIGHT) / 16.0;

    private ThatchBedSleeper() {}

    static void before(RenderPlayerEvent.Pre event) {
        if (isOnThatch(event.getEntity())) {
            event.getPoseStack().translate(0, -LOWER, 0);
        }
    }

    static void after(RenderPlayerEvent.Post event) {
        if (isOnThatch(event.getEntity())) {
            event.getPoseStack().translate(0, LOWER, 0);
        }
    }

    private static boolean isOnThatch(Player player) {
        return player.getSleepingPos().map(pos -> player.level().getBlockState(pos).getBlock() instanceof ThatchBedBlock).orElse(false);
    }
}
