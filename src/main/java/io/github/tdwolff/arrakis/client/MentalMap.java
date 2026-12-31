package io.github.tdwolff.arrakis.client;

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
public final class MentalMap {
    /** Rough distances. The nearer a place, the bigger its mark. */
    public enum Distance {
        CLOSE("close", 100, 9), NOT_FAR("not_far", 300, 7), LONG_WALK("long_walk", 800, 6), FAR("far", 2000, 5), VERY_FAR("very_far", Double.MAX_VALUE, 4);

        private final String id;
        private final double upTo;
        private final int mark;

        Distance(String id, double upTo, int mark) {
            this.id = id;
            this.upTo = upTo;
            this.mark = mark;
        }

        public static Distance of(double blocks) {
            for (Distance distance : values()) {
                if (blocks < distance.upTo) {
                    return distance;
                }
            }
            return VERY_FAR;
        }
    }

    /** @param bearing the direction it lies in, as a yaw in degrees */
    public record Place(String name, float bearing, Distance distance, int colour) {}

    private static final int PALE = 0xF3DCB4;
    private static final int COMPASS_TOP = 22;
    private static final int GLOW_WIDTH = 15;
    private static final int GLOW_HEIGHT = 46;
    private static final int LABEL_HEIGHT = 24;

    /** How deep the player is in thought, from 0 to 1, and what they recall. */
    private static float focus;
    private static List<Place> places = List.of();

    private MentalMap() {}

    public static void show(float focus, List<Place> places) {
        MentalMap.focus = focus;
        MentalMap.places = places;
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (focus <= 0 || minecraft.player == null) {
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
        for (int i = 0; i < places.size(); i++) {
            // They come to mind one after another.
            float shown = Mth.clamp(focus * 2.2F - i * 0.24F, 0, 1);
            Place place = places.get(i);
            int x = screenX(place.bearing, yaw, across, width);
            if (shown > 0.05F && x > -60 && x < width + 60) {
                draw(graphics, minecraft.font, place, x, horizon, shown, labels);
            }
        }
    }

    private static void draw(GuiGraphics graphics, Font font, Place place, int x, int horizon, float shown, List<ScreenRectangle> labels) {
        // A soft pillar of light: a direction, not a spot.
        for (int dx = -GLOW_WIDTH; dx <= GLOW_WIDTH; dx++) {
            float strength = 1 - Math.abs(dx) / (GLOW_WIDTH + 1F);
            graphics.fillGradient(x + dx, horizon - GLOW_HEIGHT, x + dx + 1, horizon, alpha(place.colour, 0), alpha(place.colour, shown * strength * strength * 0.75F));
        }
        int mark = place.distance.mark;
        int markTop = horizon - 10 - mark / 2;
        graphics.fill(x - mark / 2 - 1, markTop - 1, x - mark / 2 + mark + 1, markTop + mark + 1, alpha(0x1A1210, shown));
        graphics.fill(x - mark / 2, markTop, x - mark / 2 + mark, markTop + mark, alpha(place.colour, shown));
        Component name = Component.translatable("mental_map.arrakis." + place.name);
        Component far = Component.translatable("mental_map.arrakis." + place.distance.id);
        // Places that lie close together have their names one below the other.
        int half = Math.max(font.width(name), font.width(far)) / 2 + 3;
        var label = new ScreenRectangle(x - half, horizon + 5, half * 2, LABEL_HEIGHT);
        while (label.top() < graphics.guiHeight() && overlapsAny(label, labels)) {
            label = new ScreenRectangle(label.left(), label.top() + LABEL_HEIGHT, label.width(), LABEL_HEIGHT);
        }
        labels.add(label);
        graphics.drawString(font, name, x - font.width(name) / 2, label.top(), alpha(0xFFFFFF, shown));
        graphics.drawString(font, far, x - font.width(far) / 2, label.top() + 10, alpha(place.colour, shown));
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
