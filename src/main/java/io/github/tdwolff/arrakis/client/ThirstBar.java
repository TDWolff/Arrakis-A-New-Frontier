package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** Ten water drops, right above the hunger bar. */
final class ThirstBar {
    private static final ResourceLocation FULL = Arrakis.id("hud/water_full");
    private static final ResourceLocation HALF = Arrakis.id("hud/water_half");
    private static final ResourceLocation EMPTY = Arrakis.id("hud/water_empty");
    private static final int DROPS = 10;
    /** The drops shake when this little water is left. */
    private static final int LOW = 4;

    private ThirstBar() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()
                || !(minecraft.getCameraEntity() instanceof Player player)) {
            return;
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        if (!data.active()) {
            return;
        }
        int right = graphics.guiWidth() / 2 + 91;
        int y = graphics.guiHeight() - minecraft.gui.rightHeight;
        // Moves the air bubbles up, too.
        minecraft.gui.rightHeight += 10;
        var random = RandomSource.create(minecraft.gui.getGuiTicks() * 312871L);
        for (int drop = 0; drop < DROPS; drop++) {
            int shake = data.water() <= LOW && random.nextInt(4) == 0 ? 1 : 0;
            int filled = data.water() - drop * 2;
            graphics.blitSprite(filled >= 2 ? FULL : filled == 1 ? HALF : EMPTY, right - drop * 8 - 9, y - shake, 9, 9);
        }
    }
}
