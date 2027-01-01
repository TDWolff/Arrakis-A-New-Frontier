package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.worm.WormNoise;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.Arrays;

/**
 * A short line in the middle of the screen, above the bars, that jumps with every step on the sand, further the more noise has built up. Once a worm has
 * heard the player it turns red and goes wild, until the worm loses them. It is only there when there is noise to show.
 */
final class Seismograph {
    /** As long as the row of hearts. */
    private static final int WIDTH = 81;
    private static final int PIXELS_PER_TICK = 2;
    /** Room it takes above the bars. */
    private static final int HEIGHT = 24;
    private static final int REACH = 8;
    private static final int WILD_REACH = 11;
    /** How the line swings after a footfall, tick by tick. */
    private static final float[] SWING = {1, -0.65F, 0.3F, -0.12F};

    private static final int CALM = 0xB4500F;
    private static final int WILD = 0xD81E12;
    private static final int SHADOW = 0x2A1006;

    /** The loudest a player can usually be, in noise per second. */
    private static final double LOUD = 9;
    private static final float APPEAR = 0.12F;
    private static final float VANISH = 0.04F;

    /** One height for each pixel, oldest first, going round and round. */
    private static final float[] TRACE = new float[WIDTH + PIXELS_PER_TICK];
    private static int newest;
    private static float shown;
    private static float lastShown;
    private static float alarm;
    private static float jolt;
    private static int joltAge;
    private static float lastStride;
    private static float lastLevel;

    /** More noise than any footstep makes between two looks. */
    private static final float SUDDEN = 3;

    private Seismograph() {}

    static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        lastShown = shown;
        if (player == null) {
            shown = 0;
            alarm = 0;
            Arrays.fill(TRACE, 0);
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        WormNoise noise = player.getData(ArrakisAttachments.WORM_NOISE);
        boolean heard = noise.heard();
        shown = Mth.clamp(shown + (heard || noise.level() >= 1 ? APPEAR : -VANISH), 0, 1);
        alarm = Mth.clamp(alarm + (heard ? 0.1F : -0.05F), 0, 1);

        // Every footfall jolts the line, and it settles again before the next.
        boolean stepped = (int) player.moveDist != (int) lastStride;
        lastStride = player.moveDist;
        joltAge++;
        if (stepped && noise.loudness() > 0.1) {
            float built = 0.3F + 0.7F * noise.level() / WormNoise.MAX;
            jolt = (float) Math.min(1, 0.25 + noise.loudness() / LOUD) * built * REACH;
            joltAge = 0;
        }
        // So does anything loud that is over in a moment, like digging up spice.
        if (noise.level() - lastLevel > SUDDEN) {
            jolt = REACH;
            joltAge = 0;
        }
        lastLevel = noise.level();
        RandomSource random = player.getRandom();
        float step = joltAge < SWING.length ? jolt * SWING[joltAge] : 0;
        // Swings from one side to the other, never the same twice.
        float wild = (player.tickCount % 2 == 0 ? 1 : -1) * (0.2F + 0.8F * random.nextFloat()) * WILD_REACH * (random.nextInt(3) == 0 ? 1 : 0.65F);
        for (int i = 0; i < PIXELS_PER_TICK; i++) {
            newest = (newest + 1) % TRACE.length;
            TRACE[newest] = Mth.lerp(alarm, step, wild);
        }
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        float partial = delta.getGameTimeDeltaPartialTick(true);
        float opacity = Mth.lerp(partial, lastShown, shown);
        if (opacity < 0.02F || minecraft.options.hideGui || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()) {
            return;
        }
        int above = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight);
        // Moves the name of the held item up, too.
        minecraft.gui.leftHeight = above + HEIGHT;
        minecraft.gui.rightHeight = above + HEIGHT;
        int left = (graphics.guiWidth() - WIDTH) / 2;
        int middle = graphics.guiHeight() - above - 4;
        int colour = alpha(blend(CALM, WILD, alarm), opacity);
        int shadow = alpha(SHADOW, opacity * 0.45F);
        // Slides between ticks, so the line runs smoothly.
        int slide = PIXELS_PER_TICK - (int) (partial * PIXELS_PER_TICK);
        graphics.drawManaged(() -> {
            draw(graphics, left + 1, middle + 1, slide, shadow);
            draw(graphics, left, middle, slide, colour);
        });
    }

    private static void draw(GuiGraphics graphics, int left, int middle, int slide, int colour) {
        int before = heightAt(0, slide);
        for (int x = 0; x < WIDTH; x++) {
            int height = heightAt(x, slide);
            // Joins up with the pixel before it, so the line never breaks.
            graphics.fill(left + x, middle - Math.max(before, height), left + x + 1, middle - Math.min(before, height) + 1, colour);
            before = height;
        }
    }

    private static int heightAt(int x, int slide) {
        int back = WIDTH - 1 - x + slide;
        return Math.round(TRACE[Math.floorMod(newest - back, TRACE.length)]);
    }

    private static int blend(int from, int to, float part) {
        return Mth.lerpInt(part, from >> 16 & 255, to >> 16 & 255) << 16 | Mth.lerpInt(part, from >> 8 & 255, to >> 8 & 255) << 8
                | Mth.lerpInt(part, from & 255, to & 255);
    }

    private static int alpha(int colour, float strength) {
        return (int) (Mth.clamp(strength, 0, 1) * 255) << 24 | colour;
    }
}
