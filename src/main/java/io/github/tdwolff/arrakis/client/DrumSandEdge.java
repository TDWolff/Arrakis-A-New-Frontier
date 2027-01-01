package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.worm.WormNoise;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The edges of the screen turn red while drum sand gives a player away, deeper the more noise has built up. It throbs with the drumming. */
final class DrumSandEdge {
    private static final int CELL = 4;
    private static final int CELLS = 9;
    /** Redder and darker than the glow of heat, and only ever a thin frame. */
    private static final int RED = 0xA80F12;
    private static final float MAX_OPACITY = 0.6F;

    private static float shown;

    private DrumSandEdge() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            shown = 0;
            return;
        }
        float noise = minecraft.player.getData(ArrakisAttachments.WORM_NOISE).level() / WormNoise.MAX;
        float wanted = Math.min(1, DrumSandSound.loudness(minecraft.player) * 1.5F) * noise;
        shown = Mth.lerp(Math.min(1, delta.getRealtimeDeltaTicks() * 0.1F), shown, wanted);
        if (minecraft.options.hideGui || shown < 0.02F) {
            return;
        }
        float opacity = MAX_OPACITY * shown * (0.75F + 0.25F * DrumSandSound.beat(minecraft.player));
        graphics.drawManaged(() -> draw(graphics, opacity));
    }

    private static void draw(GuiGraphics graphics, float opacity) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (int ring = 0; ring < CELLS; ring++) {
            int colour = (int) (255 * opacity * Mth.square(1 - ring / (float) CELLS)) << 24 | RED;
            int near = ring * CELL;
            int far = near + CELL;
            graphics.fill(near, near, width - near, far, colour);
            graphics.fill(near, height - far, width - near, height - near, colour);
            graphics.fill(near, far, far, height - far, colour);
            graphics.fill(width - far, far, width - near, height - far, colour);
        }
    }
}
