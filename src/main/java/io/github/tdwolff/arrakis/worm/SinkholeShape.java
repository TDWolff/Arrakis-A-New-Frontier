package io.github.tdwolff.arrakis.worm;

import net.minecraft.util.Mth;

/**
 * The size and timing of the sinkhole each age of worm opens. Distances are in blocks and times in ticks.
 *
 * @param radius from the centre to the rim
 * @param depth  how far the middle of the bowl sinks
 * @param mouth  radius of the mouth
 * @param throat how far the throat goes down below the mouth
 * @param escape time from the first tremble until the sand starts draining into the mouth
 * @param rise   time the sand takes to drain away and uncover the mouth
 * @param hold   time the mouth lies open
 * @param close  time from when the worm starts to sink until it stops feeding
 * @param sink   time from then until the sand starts to return
 * @param step   how many ticks the chunks of a hole take turns over, to spare slower computers
 */
public record SinkholeShape(double radius, double depth, double mouth, double throat,
                            int escape, int rise, int hold, int close, int sink, int heal, int step) {
    private static final SinkholeShape JUVENILE = new SinkholeShape(5.5, 5, 3, 5.25, 80, 30, 20, 10, 10, 80, 1);
    private static final SinkholeShape ADULT = new SinkholeShape(10.5, 9, 6, 10.5, 100, 40, 25, 12, 15, 110, 2);
    private static final SinkholeShape GRANDFATHER = new SinkholeShape(37.5, 28, 21, 22, 160, 70, 40, 24, 30, 260, 5);

    /**
     * The shaft is cut tight around the mouth, in blocks beyond its radius: just wide enough that no block pokes through
     * the inside. The sand around it is levelled into a ledge that the lip rests on, so there is no gap to see down.
     */
    private static final double SHAFT_MARGIN = 0.45;
    private static final double LEDGE_MARGIN = 1.9;
    private static final double TREMBLE = 0.35;
    /** The ground never trembles more than this many pixels. */
    private static final int TREMBLE_PIXELS = 4;

    public static SinkholeShape of(WormAge age) {
        return switch (age) {
            case JUVENILE -> JUVENILE;
            case ADULT -> ADULT;
            case GRANDFATHER -> GRANDFATHER;
        };
    }

    public int trembleEnd() {
        return (int) (escape * TREMBLE);
    }

    public int openAt() {
        return escape + rise;
    }

    public int closeAt() {
        return openAt() + hold;
    }

    public int closedAt() {
        return closeAt() + close;
    }

    public int healAt() {
        return closedAt() + sink;
    }

    public int end() {
        return healAt() + heal;
    }

    /** How far the rim of the mouth lies below the ground. */
    public double lid() {
        return depth * 0.72;
    }

    public double shaftRadius() {
        return mouth + SHAFT_MARGIN;
    }

    public double ledgeRadius() {
        return mouth + LEDGE_MARGIN;
    }

    /** How far the ledge under the lip is below the ground, in whole blocks. */
    public int ledge() {
        return Mth.ceil(lid() - mouth * 0.08);
    }

    public int fullDepth() {
        return Mth.ceil(lid() + throat) + 1;
    }

    public static double ease(double time, double from, double to) {
        double x = Mth.clamp((time - from) / (to - from), 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** How far the sand has sunk as a whole, from 0 to 1. */
    public double sunk(double time) {
        return ease(time, trembleEnd(), escape) * (1 - ease(time, healAt(), end()));
    }

    /**
     * Blocks missing from a column.
     *
     * @param above how far the top of this column is above the ground in the centre
     */
    public int depthAt(double distance, int above, double time) {
        if (distance >= radius) {
            return 0;
        }
        double bowl = depth * ease(time, trembleEnd(), escape) * Math.pow(1 - distance / radius, 0.75);
        double missing = bowl;
        if (distance < ledgeRadius()) {
            // The mouth already lies there. The sand drains out of it, from the middle outwards.
            double open = ease(time - rise * 0.3 * distance / ledgeRadius(), escape, escape + rise * 0.7);
            missing = Mth.lerp(open, bowl, Math.max(bowl, above + (distance < shaftRadius() ? fullDepth() : ledge())));
        }
        return Math.max(0, (int) Math.round(missing * (1 - ease(time, healAt(), end()))));
    }

    /**
     * How far the rim of the mouth is below the ground. The worm lies still until it has fed, then only ever sinks,
     * slowly, while the sand closes over it.
     */
    public double mouthDepth(double time) {
        return lid() + ease(time, closeAt(), end()) * (fullDepth() + mouth * 0.3);
    }

    /** Height of the warning tremble at one column, in whole pixels. */
    public int trembleAt(double distance, double angle, double time) {
        double strength = ease(time, 0, trembleEnd() * 0.4) * (1 - ease(time, trembleEnd(), trembleEnd() + 12));
        double wave = 0.5 + 0.5 * Math.sin(distance * 2.1 - time * 0.93 + Math.sin(angle * 5) * 0.6);
        return distance >= radius ? 0 : (int) Math.round(TREMBLE_PIXELS * strength * wave);
    }
}
