package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** An orange-red glow that closes in from the edges of the screen the longer a player stays hot. */
final class HeatGlow {
    /** Size of one square of the glow, in GUI pixels, so that it looks as blocky as the game. */
    private static final int CELL = 4;
    private static final int SHADES = 14;
    private static final float MAX_OPACITY = 0.9F;

    /** What is on screen, which follows the real heat smoothly. */
    private static float shown;

    private HeatGlow() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.getCameraEntity() instanceof Player player)) {
            shown = 0;
            return;
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        float heat = data.active() ? data.heat() : 0;
        shown = Mth.lerp(Math.min(1, delta.getRealtimeDeltaTicks() * 0.08F), shown, heat);
        if (minecraft.options.hideGui || shown < 0.01F) {
            return;
        }
        double time = (player.tickCount + delta.getGameTimeDeltaPartialTick(false)) / 20.0;
        // Everything is drawn in one batch.
        graphics.drawManaged(() -> draw(graphics, time));
    }

    private static void draw(GuiGraphics graphics, double time) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double inner = 1.3 - 1.12 * Math.pow(shown, 0.85);
        double opacity = MAX_OPACITY * smooth(shown / 0.35);
        for (int y = 0; y < height; y += CELL) {
            double up = (y + CELL / 2.0) / height * 2 - 1;
            int from = 0;
            int last = 0;
            for (int x = 0; x < width; x += CELL) {
                double across = (x + CELL / 2.0) / width * 2 - 1;
                double angle = Math.atan2(up, across);
                // The edge wavers slowly, like hot air.
                double distance = Math.sqrt(across * across + up * up)
                        + 0.035 * Math.sin(angle * 7 + time * 1.6) + 0.025 * Math.sin(angle * 13 - time * 2.3);
                int shade = (int) Math.round(smooth((distance - inner) / 0.8) * SHADES);
                // Neighbours of the same shade are drawn as one strip.
                if (shade != last) {
                    strip(graphics, from, x, y, last, opacity);
                    from = x;
                    last = shade;
                }
            }
            strip(graphics, from, width, y, last, opacity);
        }
    }

    private static void strip(GuiGraphics graphics, int from, int to, int y, int shade, double opacity) {
        if (shade == 0 || from == to) {
            return;
        }
        double depth = (double) shade / SHADES;
        int alpha = (int) (255 * depth * opacity);
        int red = (int) (240 - 70 * depth);
        int green = (int) (140 - 112 * depth);
        int blue = (int) (44 - 30 * depth);
        graphics.fill(from, y, to, y + CELL, alpha << 24 | red << 16 | green << 8 | blue);
    }

    private static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
