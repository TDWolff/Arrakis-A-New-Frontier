package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.character.MentalPlace;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** What a Mentat sees while focusing: which way the places they know lie, and a rough distance in words. */
final class MentalMap {
    private static final int PALE = 0xF3DCB4;
    private static final int COMPASS_TOP = 22;
    private static final int GLOW_WIDTH = 15;
    private static final int GLOW_HEIGHT = 46;
    private static final int LABEL_HEIGHT = 24;

    /** Focusing deepens over this many ticks and is lost much faster. */
    private static final float DEEPEN = 1 / 30F;
    private static final float LOSE = 1 / 8F;

    /** How deep the player is in thought, from 0 to 1, and what they recall. */
    private static float focus;
    private static float lastFocus;
    private static List<MentalPlace> places = List.of();

    private MentalMap() {}

    /** Moves the focus on by a tick. Returns true when the player has just begun, and needs to know what is around. */
    static boolean tick(boolean focusing) {
        lastFocus = focus;
        boolean begun = focusing && focus == 0;
        focus = Mth.clamp(focus + (focusing ? DEEPEN : -LOSE), 0, 1);
        if (begun) {
            places = List.of();
        }
        return begun;
    }

    static void recall(List<MentalPlace> recalled) {
        places = recalled;
    }

    static void forget() {
        focus = 0;
        lastFocus = 0;
        places = List.of();
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        float focus = Mth.lerp(delta.getGameTimeDeltaPartialTick(true), lastFocus, MentalMap.focus);
        if (focus <= 0 || minecraft.options.hideGui || minecraft.player == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float partial = delta.getGameTimeDeltaPartialTick(true);
        float yaw = minecraft.player.getViewYRot(partial);
        double vertical = Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2);
        double across = vertical * width / height;
        int horizon = (int) Mth.clamp(height / 2.0 - Math.tan(Math.toRadians(minecraft.player.getViewXRot(partial))) / vertical * height / 2, 78, height - 70);

        graphics.fill(0, 0, width, height, alpha(0x1A1430, focus * 0.4F));
        graphics.fill(16, COMPASS_TOP, width - 16, COMPASS_TOP + 1, alpha(PALE, focus));
        String[] points = Component.translatable("mental_map.arrakis.points").getString().split(",");
        for (int degrees = 0; degrees < 360; degrees += 15) {
            int x = screenX(degrees, yaw, across, width);
            if (x < 16 || x > width - 16) {
                continue;
            }
            boolean named = degrees % 90 == 0;
            graphics.fill(x, COMPASS_TOP, x + 1, COMPASS_TOP + (named ? 6 : 3), alpha(PALE, focus));
            if (named && focus > 0.1F) {
                // A yaw of 0 faces south.
                String name = points[(degrees / 90 + 2) % 4];
                graphics.drawString(minecraft.font, name, x - minecraft.font.width(name) / 2, COMPASS_TOP - 11, alpha(PALE, focus));
            }
        }
        List<ScreenRectangle> labels = new ArrayList<>();
        // However many there are, the last is clear once the focus is at its deepest.
        float wait = Math.min(0.24F, 1.2F / Math.max(1, places.size() - 1));
        for (int i = 0; i < places.size(); i++) {
            // They come to mind one after another.
            float shown = Mth.clamp(focus * 2.2F - i * wait, 0, 1);
            MentalPlace place = places.get(i);
            int x = screenX(place.bearing(), yaw, across, width);
            if (shown > 0.05F && x > -60 && x < width + 60) {
                draw(graphics, minecraft.font, place, x, horizon, shown, labels);
            }
        }
    }

    private static void draw(GuiGraphics graphics, Font font, MentalPlace place, int x, int horizon, float shown, List<ScreenRectangle> labels) {
        // A soft pillar of light: a direction, not a spot.
        for (int dx = -GLOW_WIDTH; dx <= GLOW_WIDTH; dx++) {
            float strength = 1 - Math.abs(dx) / (GLOW_WIDTH + 1F);
            graphics.fillGradient(x + dx, horizon - GLOW_HEIGHT, x + dx + 1, horizon, alpha(place.kind().colour, 0), alpha(place.kind().colour, shown * strength * strength * 0.75F));
        }
        int mark = place.distance().mark;
        int markTop = horizon - 10 - mark / 2;
        graphics.fill(x - mark / 2 - 1, markTop - 1, x - mark / 2 + mark + 1, markTop + mark + 1, alpha(0x1A1210, shown));
        graphics.fill(x - mark / 2, markTop, x - mark / 2 + mark, markTop + mark, alpha(place.kind().colour, shown));
        Component name = Component.translatable("mental_map.arrakis." + place.kind().id);
        Component far = Component.translatable("mental_map.arrakis." + place.distance().id);
        // Places that lie close together have their names one below the other.
        int half = Math.max(font.width(name), font.width(far)) / 2 + 3;
        var label = new ScreenRectangle(x - half, horizon + 5, half * 2, LABEL_HEIGHT);
        while (label.top() < graphics.guiHeight() && overlapsAny(label, labels)) {
            label = new ScreenRectangle(label.left(), label.top() + LABEL_HEIGHT, label.width(), LABEL_HEIGHT);
        }
        labels.add(label);
        graphics.drawString(font, name, x - font.width(name) / 2, label.top(), alpha(0xFFFFFF, shown));
        graphics.drawString(font, far, x - font.width(far) / 2, label.top() + 10, alpha(place.kind().colour, shown));
    }

    private static boolean overlapsAny(ScreenRectangle label, List<ScreenRectangle> labels) {
        return labels.stream().anyMatch(label::overlaps);
    }

    /** Where a direction meets the screen, or far off it when it is behind the player. */
    private static int screenX(float bearing, float yaw, double across, int width) {
        float turn = Mth.wrapDegrees(bearing - yaw);
        return Math.abs(turn) > 80 ? -1000 : (int) Math.round(width / 2.0 * (1 + Math.tan(Math.toRadians(turn)) / across));
    }

    private static int alpha(int colour, float strength) {
        return (int) (Mth.clamp(strength, 0, 1) * 255) << 24 | colour & 0xFFFFFF;
    }
}
