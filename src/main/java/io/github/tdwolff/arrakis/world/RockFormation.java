package io.github.tdwolff.arrakis.world;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * One group of rocks in the deep desert, built from a few simple solids. Each solid says how far inside it a point is, in
 * blocks, and is negative outside. Heights are measured from the flat sand.
 */
public final class RockFormation {
    /** Nothing reaches further than this from the middle, or higher or deeper than these. */
    public static final int REACH = 80;
    public static final int TOP = 90;
    public static final int BOTTOM = -20;

    /** The kinds of formation, and how common each is. */
    public enum Kind {
        NEEDLE(3), TABLE(2), MUSHROOM(3), HOODOO(3), ARCH(3), WINDOW(3), BRIDGE(4), CROWN(2);

        private static final int TOTAL = 23;
        private final int weight;

        Kind(int weight) {
            this.weight = weight;
        }

        static Kind pick(SplittableRandom random) {
            int roll = random.nextInt(TOTAL);
            for (Kind kind : values()) {
                roll -= kind.weight;
                if (roll < 0) {
                    return kind;
                }
            }
            throw new IllegalStateException("weights do not add up to " + TOTAL);
        }
    }

    /** How often a single rock has a second one beside it, joined by a bridge if both are tall enough. */
    private static final double COMPANION_CHANCE = 0.4;
    private static final double OUTSIDE = -1000;
    /** Rocks are never thinner than this, or weather would cut them through and leave pieces in the air. */
    private static final double CORE = 3.4;

    private interface Solid {
        /**
         * @param worn how far the weather has moved the sides here. It leaves the tops alone, or it would cut bits of them
         *             loose.
         */
        double inside(double x, double y, double z, double worn);
    }

    private final List<Solid> solids = new ArrayList<>();
    private final SplittableRandom random;
    private final double phase;

    public RockFormation(long seed) {
        this(new SplittableRandom(seed), null);
    }

    public RockFormation(long seed, Kind kind) {
        this(new SplittableRandom(seed), kind);
    }

    private RockFormation(SplittableRandom random, Kind wanted) {
        this.random = random;
        phase = between(0, 100);
        Kind kind = wanted == null ? Kind.pick(random) : wanted;
        double heading = between(0, Math.PI * 2);
        double alongX = Math.cos(heading);
        double alongZ = Math.sin(heading);
        switch (kind) {
            case ARCH -> arch(alongX, alongZ);
            case WINDOW -> window(alongX, alongZ);
            case BRIDGE -> {
                double apart = between(17, 25);
                double left = between(28, 48);
                double right = between(28, 48);
                column(single(), -alongX * apart, -alongZ * apart, between(9, 13), left);
                column(single(), alongX * apart, alongZ * apart, between(9, 13), right);
                bridge(-alongX * apart, -alongZ * apart, alongX * apart, alongZ * apart, Math.min(left, right));
            }
            case CROWN -> crown(heading);
            default -> {
                double height = height(kind);
                column(kind, 0, 0, radius(kind), height);
                if (random.nextDouble() < COMPANION_CHANCE) {
                    Kind other = single();
                    double otherHeight = height(other);
                    double apart = between(32, 42);
                    column(other, alongX * apart, alongZ * apart, radius(other) * 0.85, otherHeight);
                    if (Math.min(height, otherHeight) > 22) {
                        bridge(0, 0, alongX * apart, alongZ * apart, Math.min(height, otherHeight));
                    }
                }
            }
        }
    }

    /** How far inside the rock a point is, with x and z measured from the middle. Negative outside. */
    public double inside(double x, double y, double z) {
        double inside = weathered(x, y, z);
        // Near the surface a corner can stick out with no rock touching it.
        if (inside > 0 && inside < 1.5 && weathered(x + 1, y, z) <= 0 && weathered(x - 1, y, z) <= 0 && weathered(x, y + 1, z) <= 0
                && weathered(x, y - 1, z) <= 0 && weathered(x, y, z + 1) <= 0 && weathered(x, y, z - 1) <= 0) {
            return OUTSIDE;
        }
        return inside;
    }

    private double weathered(double x, double y, double z) {
        if (y > TOP || y < BOTTOM || x * x + z * z > REACH * REACH) {
            return OUTSIDE;
        }
        // Worn into layers, with a little roughness so nothing is perfectly round.
        double worn = 0.7 * Math.sin(y * 0.95 + phase) + 0.5 * Math.sin(y * 0.41 + phase * 2)
                + 0.9 * Math.sin(x * 0.31 + y * 0.13 + phase) * Math.sin(z * 0.29 - y * 0.17 + phase * 3);
        double most = OUTSIDE;
        for (Solid solid : solids) {
            most = Math.max(most, solid.inside(x, y, z, worn));
        }
        return most;
    }

    private double between(double from, double to) {
        return from + random.nextDouble() * (to - from);
    }

    private Kind single() {
        Kind[] singles = {Kind.NEEDLE, Kind.MUSHROOM, Kind.HOODOO, Kind.NEEDLE, Kind.TABLE};
        return singles[random.nextInt(singles.length)];
    }

    private double height(Kind kind) {
        return switch (kind) {
            case TABLE -> between(13, 24);
            case MUSHROOM -> between(22, 36);
            case HOODOO -> between(28, 50);
            default -> between(36, 72);
        };
    }

    private double radius(Kind kind) {
        return switch (kind) {
            case TABLE -> between(15, 23);
            case MUSHROOM -> between(11, 16);
            case HOODOO -> between(9, 12);
            default -> between(11, 16);
        };
    }

    /** Rubble at the foot of every rock, low enough to walk up from the sand. */
    private static double skirt(double y) {
        return 8 * Math.exp(-Math.max(0, y) / 3.2);
    }

    private void column(Kind kind, double x, double z, double radius, double height) {
        double lean = kind == Kind.TABLE ? 0 : between(0, kind == Kind.NEEDLE ? 0.16 : 0.07) * height;
        double leanTo = between(0, Math.PI * 2);
        double leanX = Math.cos(leanTo) * lean;
        double leanZ = Math.sin(leanTo) * lean;
        double knots = Math.max(2, Math.round(height / 11));
        double stretch = between(0, 0.22);
        double stretchTo = between(0, Math.PI * 2);
        solids.add((px, py, pz, worn) -> {
            double up = Math.clamp(py / height, 0, 1);
            double dx = px - x - leanX * up * up;
            double dz = pz - z - leanZ * up * up;
            double distance = Math.hypot(dx, dz) * (1 + stretch * Math.cos(2 * (Math.atan2(dz, dx) - stretchTo)));
            return Math.min(Math.max(CORE, radius * profile(kind, up, knots)) + skirt(py) - distance + worn, height + 1 - 3 * (distance / radius) * (distance / radius) - py);
        });
    }

    /** Width of a rock at each height, as a share of its radius. */
    private static double profile(Kind kind, double up, double knots) {
        return switch (kind) {
            case TABLE -> 1 - 0.14 * up;
            // A thin neck under a wide cap.
            case MUSHROOM -> up < 0.55 ? 0.62 - 0.24 * Math.sin(Math.PI * Math.min(1, up / 0.75))
                    : up < 0.72 ? 0.45 + 0.72 * (up - 0.55) / 0.17 : 1.17 - 1.1 * Math.pow((up - 0.72) / 0.28, 2.2);
            // A stack of rounded boulders.
            case HOODOO -> (0.98 - 0.4 * up) * (0.72 + 0.34 * Math.abs(Math.sin(Math.PI * knots * up + 0.5)));
            // Broken steps up to a narrow point.
            default -> 1 - 0.55 * Math.floor(up * 4.99) / 5 - 0.42 * up;
        };
    }

    /** A walkway of rock between two columns, thinnest in the middle. It starts and ends inside them. */
    private void bridge(double x1, double z1, double x2, double z2, double lowest) {
        double length = Math.hypot(x2 - x1, z2 - z1);
        double alongX = (x2 - x1) / length;
        double alongZ = (z2 - z1) / length;
        double height = lowest * between(0.5, 0.62);
        double hump = between(2, 5);
        solids.add((px, py, pz, worn) -> {
            double along = (px - x1) * alongX + (pz - z1) * alongZ;
            if (along < 0 || along > length) {
                return OUTSIDE;
            }
            double across = Math.abs((pz - z1) * alongX - (px - x1) * alongZ);
            double fromMiddle = 2 * along / length - 1;
            double deck = height + hump * (1 - fromMiddle * fromMiddle);
            double thick = 3.4 + 5 * fromMiddle * fromMiddle;
            // Flat enough on top to walk on, and vaulted underneath.
            return Math.min(3.6 + 2.5 * fromMiddle * fromMiddle - across + worn * 0.5, Math.min(deck - py, py - (deck - 2 * thick)));
        });
    }

    /** A single great hoop of rock. */
    private void arch(double alongX, double alongZ) {
        double span = between(17, 27);
        double tall = between(0.85, 1.25);
        double thick = between(5.5, 7.5);
        double heavy = between(-0.3, 0.3);
        solids.add((px, py, pz, worn) -> {
            double along = px * alongX + pz * alongZ;
            double across = pz * alongX - px * alongZ;
            double up = Math.max(0, py) / tall;
            double ring = Math.abs(Math.hypot(along, up) - span);
            // Thinner overhead, and one leg stouter than the other.
            double width = thick * (1.25 - 0.4 * Math.min(1, up / span) + heavy * along / span);
            return width + skirt(py) * 0.8 - Math.hypot(ring, across * 0.8) + worn;
        });
    }

    /** A long thin wall with one or two holes worn through it. */
    private void window(double alongX, double alongZ) {
        double length = between(24, 38);
        double thick = between(5, 7.5);
        double height = between(26, 42);
        double hole = between(7.5, 10.5);
        double peak = between(-0.35, 0.35) * length;
        // Under the highest part, so there is always rock left over it.
        double holeAt = peak + between(-0.15, 0.15) * length;
        double holeUp = between(0.32, 0.5) * height;
        boolean second = random.nextBoolean();
        solids.add((px, py, pz, worn) -> {
            double along = px * alongX + pz * alongZ;
            double across = Math.abs(pz * alongX - px * alongZ);
            double up = Math.clamp(py / height, 0, 1);
            double crest = height * (1 - 0.45 * Math.min(1, Math.abs(along - peak) / length));
            double pastEnd = Math.abs(along) - length * (1 - 0.25 * up);
            double pastSide = across - thick * (1.25 - 0.5 * up);
            // The rubble goes round the corners.
            double past = Math.max(pastEnd, pastSide) < 0 ? Math.max(pastEnd, pastSide) : Math.hypot(Math.max(0, pastEnd), Math.max(0, pastSide));
            double wall = Math.min(skirt(py) - past + worn, crest - py);
            wall = Math.min(wall, Math.hypot(along - holeAt, (py - holeUp) * 0.85) - hole + worn * 0.5);
            if (second) {
                double other = holeAt > 0 ? holeAt - length * 0.7 : holeAt + length * 0.7;
                wall = Math.min(wall, Math.hypot(along - other, py - holeUp * 0.8) - hole * 0.6 + worn * 0.5);
            }
            return wall;
        });
    }

    /** A ring of needles of different heights, with bridges between some neighbours. */
    private void crown(double heading) {
        int points = 4 + random.nextInt(3);
        double ring = between(20, 28);
        double[] x = new double[points];
        double[] z = new double[points];
        double[] height = new double[points];
        for (int i = 0; i < points; i++) {
            double angle = heading + (i + between(-0.2, 0.2)) * Math.PI * 2 / points;
            x[i] = Math.cos(angle) * ring;
            z[i] = Math.sin(angle) * ring;
            height[i] = between(20, 58);
            column(random.nextInt(3) == 0 ? Kind.HOODOO : Kind.NEEDLE, x[i], z[i], between(7, 10), height[i]);
        }
        for (int i = 0; i < points; i++) {
            int next = (i + 1) % points;
            if (random.nextInt(3) != 0 && Math.min(height[i], height[next]) > 22) {
                bridge(x[i], z[i], x[next], z[next], Math.min(height[i], height[next]));
            }
        }
    }
}
