package io.github.tdwolff.arrakis.worm;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The warning before a charge: the worm bursts straight up out of the sand, hangs there with its mouth open while it looks
 * for its prey, then topples towards it and crashes back in. The chase starts after that. Its shape follows from the time
 * alone, so that servers and players agree. Lengths are in worm widths and times in ticks.
 *
 * @param length how much of the body comes out
 */
public record WormBreach(double length, int rise, int hang, int fall, int sink) {
    /** How long it stays out of sight before it comes up again to chase. */
    public static final int HIDDEN = 20;
    /** How far below the sand the body is still drawn. */
    public static final double ROOT = 0.7;

    private static final WormBreach JUVENILE = new WormBreach(3.6, 16, 42, 24, 14);
    private static final WormBreach ADULT = new WormBreach(3.2, 24, 52, 30, 18);
    private static final WormBreach GRANDFATHER = new WormBreach(2.3, 48, 72, 56, 34);

    public static WormBreach of(WormAge age) {
        return switch (age) {
            case JUVENILE -> JUVENILE;
            case ADULT -> ADULT;
            case GRANDFATHER -> GRANDFATHER;
        };
    }

    /** When it starts to fall. Until then it turns to face its prey. */
    public int topples() {
        return rise + hang;
    }

    /** When the head hits the sand. */
    public int lands() {
        return topples() + fall;
    }

    /** When all of it is gone. */
    public int gone() {
        return lands() + sink;
    }

    public int end() {
        return gone() + HIDDEN;
    }

    /** How far ahead the head lands: the other foot of half a circle. */
    public double landing() {
        return 2 * length / Math.PI;
    }

    /** How much of the body is out at a time. It shoots up and slows down at the top. */
    public double out(double time) {
        return length * (1 - Math.pow(1 - Mth.clamp(time / rise, 0, 1), 2.4));
    }

    /** How far the head has bent over by then, in radians: 0 is straight up, and a half turn points it into the sand. */
    private double bend(double time) {
        double up = Mth.clamp(time / rise, 0, 1);
        double hung = Mth.clamp((time - rise) / hang, 0, 1);
        double fallen = Mth.clamp((time - topples()) / fall, 0, 1);
        double leaning = 0.12 + 0.18 * up + 0.5 * hung * hung * (3 - 2 * hung) + 0.07 * Math.sin(hung * Math.PI * 3);
        // Slowly at first, and then all at once.
        return Mth.lerp(Math.pow(fallen, 2.2), leaning, Math.PI);
    }

    /** How deep the whole arch has sunk. */
    private double sunk(double time) {
        double part = Mth.clamp((time - lands()) / sink, 0, 1);
        return Math.pow(part, 1.4) * (length / Math.PI + 0.9);
    }

    /**
     * The middle of the body at one spot.
     *
     * @param along how far up the body from where it leaves the sand. Less than 0 is below it
     * @return x ahead of that place, and y above it
     */
    public Vec3 spot(double along, double time) {
        double curve = curve(time);
        double down = sunk(time);
        return along <= 0 ? new Vec3(0, along - down, 0)
                : new Vec3((1 - Math.cos(curve * along)) / curve, Math.sin(curve * along) / curve - down, 0);
    }

    /** Which way the body points at one spot, towards the head: x is ahead and y is up. */
    public Vec3 direction(double along, double time) {
        double angle = curve(time) * Math.max(0, along);
        return new Vec3(Math.sin(angle), Math.cos(angle), 0);
    }

    private double curve(double time) {
        return bend(time) / Math.max(0.2, out(time));
    }
}
