package io.github.tdwolff.arrakis.worm;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The warning before a charge. The head bursts out of the sand, hangs there while the worm looks for its prey, and then
 * leads the way over an arch and back into the sand. The rest of the body follows through the very same arch, like a
 * slinky, until the tail has gone down after it. The chase starts after that. The arch never changes, and how far the head
 * has come follows from the time alone, so servers and players agree. Lengths are in worm widths and times in ticks.
 */
public final class WormBreach {
    /** How long it stays out of sight before it comes up again to chase. */
    public static final int HIDDEN = 20;
    /** How far below the sand the body is still drawn. */
    public static final double ROOT = 0.7;

    private static final int POINTS = 200;
    /** How tall the arch is for its width: its legs stay straight for longer the higher this is. */
    private static final double STEEP = 1.25;
    /** How far along the arch the head stops to look, and how far it drifts meanwhile. */
    private static final double LOOKS = 0.40;
    private static final double DRIFTS = 0.06;
    /** The head falls faster and faster until it lands. */
    private static final double FALLS = 1.5;

    private static final WormBreach JUVENILE = new WormBreach(7.7, 16, 36, 34);
    private static final WormBreach ADULT = new WormBreach(7.3, 24, 46, 44);
    private static final WormBreach GRANDFATHER = new WormBreach(5.8, 48, 62, 64);

    /** The length of the arch, from where the worm comes out to where it goes in. */
    private final double length;
    private final int rise;
    private final int hang;
    private final int fall;
    /** How far the body moves each tick once the head is down. */
    private final double speed;
    private final int follow;
    private final Vec3[] arch = new Vec3[POINTS + 1];

    private WormBreach(double length, int rise, int hang, int fall) {
        this.length = length;
        this.rise = rise;
        this.hang = hang;
        this.fall = fall;
        speed = FALLS * length * (1 - LOOKS - DRIFTS) / fall;
        follow = Mth.ceil((WormEntity.BODY_LENGTH + ROOT) / speed);
        arch[0] = Vec3.ZERO;
        for (int i = 0; i < POINTS; i++) {
            arch[i + 1] = arch[i].add(direction((i + 0.5) / POINTS * length).scale(length / POINTS));
        }
    }

    public static WormBreach of(WormAge age) {
        return switch (age) {
            case JUVENILE -> JUVENILE;
            case ADULT -> ADULT;
            case GRANDFATHER -> GRANDFATHER;
        };
    }

    public double length() {
        return length;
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
        return topples() + fall;
    }

    /** When the tail has followed it down. */
    public int gone() {
        return lands() + follow;
    }

    public int end() {
        return gone() + HIDDEN;
    }

    /** How far ahead the head lands. */
    public double landing() {
        return arch[POINTS].x;
    }

    /** How far along the arch the head has come. More than the length of it is under the sand on the far side. */
    public double head(double time) {
        if (time < rise) {
            // Shoots up, and slows down at the top.
            return length * LOOKS * (1 - Math.pow(1 - Math.max(0, time) / rise, 2.4));
        }
        if (time < topples()) {
            return length * (LOOKS + DRIFTS * smooth((time - rise) / hang));
        }
        double falling = time - topples();
        return falling < fall ? length * Mth.lerp(Math.pow(falling / fall, FALLS), LOOKS + DRIFTS, 1) : length + speed * (falling - fall);
    }

    /**
     * One spot on the arch. Before its start and past its end it runs straight down into the sand.
     *
     * @return x ahead of where the worm comes out, and y above it
     */
    public Vec3 spot(double along) {
        if (along <= 0) {
            return new Vec3(0, along, 0);
        }
        if (along >= length) {
            return new Vec3(landing(), arch[POINTS].y + length - along, 0);
        }
        double place = along / length * POINTS;
        int point = Math.min(POINTS - 1, (int) place);
        return arch[point].lerp(arch[point + 1], place - point);
    }

    /** Which way the body points at one spot, towards the head: x is ahead and y is up. */
    public Vec3 direction(double along) {
        double angle = Math.PI * smooth((along / length - 0.5) * STEEP + 0.5);
        return new Vec3(Math.sin(angle), Math.cos(angle), 0);
    }

    private static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
