package io.github.tdwolff.arrakis.worm;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * The warning before a charge. The head bursts out of the sand, hangs there while the worm looks for its prey, and then
 * leads the way over an arch and back into the sand. The rest of the body pours through the very same arch after it, like a
 * slinky. It never jumps clear: both ends stay in the sand, and the arch sinks lower and lower while the body slides on,
 * so the tail is never seen. The chase starts after that. All of it follows from the time alone, so servers and players agree. Lengths are in worm widths and times in ticks.
 */
public final class WormBreach {
    /** How long it stays out of sight before it comes up again to chase. */
    public static final int HIDDEN = 20;
    /** How far below the sand the body is still drawn. */
    public static final double ROOT = 0.7;

    private static final int POINTS = 120;
    /** How tall the arch is for its width: its legs stay straight for longer the higher this is. */
    private static final double STEEP = 1.25;
    /** How far along the arch the head stops to look, and how far it drifts meanwhile. */
    private static final double LOOKS = 0.40;
    private static final double DRIFTS = 0.06;
    /** How much of the body pours through once the head is down: first at full height, and then while the arch sinks. */
    private static final double POURS = 1.5;
    private static final double SINKS = 3;
    /** Deep enough for none of the body to show. */
    private static final double BURIED = 0.8;
    /** Blocks per tick, each tick. A little more than on Earth, or worms this big would seem to float. */
    private static final double GRAVITY = 14 / 400.0;
    /** The speed a worm can manage by itself, without falling, in blocks per tick for one block of width. It grows with the root of that. */
    private static final double LIFTS = 0.045;
    private static final double PUSHES = 0.13;
    private static final double GATHERS = 0.02;
    /** Sand drags at the body once the head is in it. This much of its speed is left in the end, and it takes this long. */
    private static final double DRAGGED = 0.7;
    private static final double DRAG_TICKS = 15;
    /** Steps to work out for each tick. */
    private static final int STEPS = 20;

    private static final WormBreach JUVENILE = new WormBreach(WormAge.JUVENILE, 7.7, 32);
    private static final WormBreach ADULT = new WormBreach(WormAge.ADULT, 7.3, 42);
    private static final WormBreach GRANDFATHER = new WormBreach(WormAge.GRANDFATHER, 5.8, 50);

    /** The length of the arch while it stands, from where the worm comes out to where it goes in. */
    private final double length;
    private final int rise;
    private final int hang;
    private final int lands;
    private final int gone;
    /** How far along the arch the head has come after each tick. */
    private final double[] heads;
    private final Arch standing;

    /**
     * Sends the head along the arch under its own weight. It is thrown up just hard enough to reach the top, slows down all
     * the way there, tips over slowly and then falls faster and faster. So bigger worms take longer without being told to.
     */
    private WormBreach(WormAge age, double length, int hang) {
        this.length = length;
        this.hang = hang;
        standing = new Arch(1, 0);
        double width = age.width;
        double strength = Math.sqrt(width);
        double looks = length * LOOKS;
        double highest = standing.spot(length / 2).y * width;
        double rest = standing.spot(looks).y * width;
        var ticks = new DoubleArrayList();
        ticks.add(0);
        double head = 0;
        while (head < looks) {
            for (int i = 0; i < STEPS; i++) {
                head += speed(LIFTS * strength, rest - standing.spot(head).y * width) / width / STEPS;
            }
            ticks.add(Math.min(head, looks));
        }
        rise = ticks.size() - 1;
        for (int i = 1; i <= hang; i++) {
            ticks.add(looks + length * DRIFTS * smooth((double) i / hang));
        }
        head = looks + length * DRIFTS;
        double speed = 0;
        while (head < length) {
            for (int i = 0; i < STEPS; i++) {
                speed = head < length / 2 ? Math.min(PUSHES * strength, speed + GATHERS * strength / STEPS)
                        : speed(PUSHES * strength, highest - standing.spot(head).y * width);
                head += speed / width / STEPS;
            }
            ticks.add(head);
        }
        lands = ticks.size() - 1;
        for (int time = 1; head < length + POURS + SINKS; time++) {
            head += speed * (DRAGGED + (1 - DRAGGED) * Math.exp(-time / DRAG_TICKS)) / width;
            ticks.add(head);
        }
        gone = ticks.size() - 1;
        heads = ticks.toDoubleArray();
    }

    /** How fast something moves that had a speed and has since fallen so many blocks. */
    private static double speed(double before, double fallen) {
        return Math.sqrt(before * before + 2 * GRAVITY * Math.max(0, fallen));
    }

    public static WormBreach of(WormAge age) {
        return switch (age) {
            case JUVENILE -> JUVENILE;
            case ADULT -> ADULT;
            case GRANDFATHER -> GRANDFATHER;
        };
    }

    public int rise() {
        return rise;
    }

    public int hang() {
        return hang;
    }

    /** When the head goes over. Until then the worm turns to face its prey. */
    public int topples() {
        return rise + hang;
    }

    /** When the head hits the sand. */
    public int lands() {
        return lands;
    }

    /** When none of it shows any more. */
    public int gone() {
        return gone;
    }

    public int end() {
        return gone() + HIDDEN;
    }

    /** How far ahead the head lands. */
    public double landing() {
        return standing.points[POINTS].x;
    }

    /** How far along the standing arch the head has come. */
    public double head(double time) {
        int tick = Mth.clamp((int) time, 0, heads.length - 1);
        return Mth.lerp(Mth.clamp(time - tick, 0, 1), heads[tick], heads[Math.min(heads.length - 1, tick + 1)]);
    }

    /** The arch as it stands at a time. It keeps its shape until well after the head is down, and then sinks. */
    public Arch arch(double time) {
        double part = Mth.clamp((head(time) - length - POURS) / SINKS, 0, 1);
        return part == 0 ? standing : new Arch(1 - smooth(part), part * part * BURIED);
    }

    /** Which way the body points at one spot on the standing arch, towards the head: x is ahead and y is up. */
    private Vec3 direction(double along) {
        double angle = Math.PI * smooth((along / length - 0.5) * STEEP + 0.5);
        return new Vec3(Math.sin(angle), Math.cos(angle), 0);
    }

    /** The line that the middle of the body follows. It always has both feet in the sand. */
    public final class Arch {
        private final Vec3[] points = new Vec3[POINTS + 1];
        /** How far along each point is. */
        private final double[] along = new double[POINTS + 1];

        /**
         * @param height a share of how high it stands at first
         * @param sunk   how far it has gone down besides
         */
        private Arch(double height, double sunk) {
            Vec3 at = Vec3.ZERO;
            points[0] = new Vec3(0, -sunk, 0);
            for (int i = 0; i < POINTS; i++) {
                at = at.add(WormBreach.this.direction((i + 0.5) / POINTS * WormBreach.this.length).scale(WormBreach.this.length / POINTS));
                points[i + 1] = new Vec3(at.x, at.y * height - sunk, 0);
                along[i + 1] = along[i] + points[i + 1].distanceTo(points[i]);
            }
        }

        /** From where the worm comes out to where it goes in. It gets shorter as the arch sinks. */
        public double length() {
            return along[POINTS];
        }

        /**
         * One spot on the arch. Before its start and past its end it runs straight down into the sand.
         *
         * @return x ahead of where the worm comes out, and y above it
         */
        public Vec3 spot(double place) {
            if (place <= 0) {
                return points[0].add(0, place, 0);
            }
            if (place >= length()) {
                return points[POINTS].add(0, length() - place, 0);
            }
            int point = pointBefore(place);
            return points[point].lerp(points[point + 1], (place - along[point]) / (along[point + 1] - along[point]));
        }

        /** Which way the body points at one spot, towards the head: x is ahead and y is up. */
        public Vec3 direction(double place) {
            if (place <= 0 || place >= length()) {
                return new Vec3(0, place <= 0 ? 1 : -1, 0);
            }
            int point = pointBefore(place);
            return points[point + 1].subtract(points[point]).normalize();
        }

        private int pointBefore(double place) {
            int found = Arrays.binarySearch(along, place);
            return Mth.clamp(found < 0 ? -found - 2 : found, 0, POINTS - 1);
        }
    }

    /** How far along the arch the head is, measured on the arch as it stands at that time. Past its end it is under the sand. */
    public double headOn(Arch arch, double time) {
        return arch.length() + head(time) - length;
    }

    private static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
