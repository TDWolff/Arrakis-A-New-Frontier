package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The dust a moving worm throws up: mostly soft clouds that roll along the body, with a few grains of sand. It bursts
 * from a fan of vents around the nose and a row down each flank, each pulsing in its own time, so it reads as separate
 * plumes. Client only, and the ground itself never changes. Distances are in worm widths, speeds in blocks per second.
 */
final class WormDust {
    private static final double PER_TICK = 1 / 20.0;
    private static final int NOSE_VENTS = 7;
    private static final int FLANK_VENTS = 7;
    /** Share of the dust that comes from the nose rather than the flanks. */
    private static final double NOSE_SHARE = 0.47;
    private static final int TRIES = 28;
    private static final int MOUTH_PUFFS = 16;
    /** The grandfather's puffs are huge, so it makes fewer of them, to spare slower computers. */
    private static final double GRANDFATHER_AMOUNT = 0.65;
    private static final double GRAINS = 0.1;

    private final Level level;
    private final RandomSource random;
    private final double width;
    /** Dust flies further from larger worms, but not in proportion. */
    private final double force;
    private final double amount;
    private final BlockParticleOption grain =
            new BlockParticleOption(ParticleTypes.BLOCK, ArrakisBlocks.DUNE_SAND.get().defaultBlockState());

    WormDust(Level level, RandomSource random, WormAge age, double strength) {
        this.level = level;
        this.random = random;
        width = age.width;
        force = Math.sqrt(width);
        amount = strength * (age == WormAge.GRANDFATHER ? GRANDFATHER_AMOUNT : 1);
    }

    /**
     * @param path    where the body lies, newest first, one point every tenth of a width
     * @param from    the first part of the path with any body above ground, in widths
     * @param to      the last part of the path with any body above ground
     * @param opening how far the mouth is open, from 0 to 1
     */
    void alongBody(Vec3 position, Vec3 ahead, List<Vec3> path, double from, double to, float opening, double time) {
        int tries = Mth.ceil(TRIES * amount);
        for (int i = 0; i < tries; i++) {
            if (random.nextDouble() < NOSE_SHARE) {
                // The open mouth makes its own dust.
                if (from <= 0 && opening < 0.5F) {
                    int vent = random.nextInt(NOSE_VENTS);
                    double angle = (vent / (NOSE_VENTS - 1.0) - 0.5) * Math.PI * 0.95;
                    puff(position, ahead, 0.1 + Math.cos(angle) * 0.42, Math.sin(angle) * 0.47, Math.cos(angle), Math.sin(angle),
                            1, time * 0.25 + vent * 2.1);
                }
                continue;
            }
            int vent = random.nextInt(FLANK_VENTS);
            double back = 0.3 + vent * 0.42;
            int index = (int) Math.round(back * 10);
            if (back < from || back > to || index + 1 >= path.size()) {
                continue;
            }
            int side = random.nextBoolean() ? 1 : -1;
            Vec3 place = path.get(index);
            Vec3 along = path.get(index - 1).subtract(path.get(index + 1)).multiply(1, 0, 1).normalize();
            puff(place, along, 0, side * 0.47, -0.15, side, 0.85 - vent * 0.085, time * 0.25 + vent * 1.7 + (side > 0 ? 2.6 : 0));
        }
    }

    /** One burst from a vent. Most of it rolls away low, and some is thrown up in a plume. */
    private void puff(Vec3 centre, Vec3 ahead, double forward, double across, double push, double out, double power, double beat) {
        double pulse = Mth.clamp(0.35 + 0.75 * Math.sin(beat), 0, 1);
        if (random.nextDouble() > pulse + 0.1) {
            return;
        }
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 at = centre.add(ahead.scale((forward + jitter(0.045)) * width)).add(side.scale((across + jitter(0.045)) * width));
        double ground = WormTerrain.ground(level, Mth.floor(at.x), Mth.floor(at.z));
        double up = force * (1.6 + random.nextDouble() * 3.6) * power * pulse;
        boolean high = random.nextDouble() < 0.25;
        Vec3 speed = ahead.scale(push * force * 0.45 * random.nextDouble())
                .add(side.scale(out * force * (high ? 0.3 : 0.55) * random.nextDouble()))
                .add(0, up * (high ? 0.62 : 0.16), 0);
        haze(new Vec3(at.x, ground + random.nextDouble() * width * 0.1, at.z), speed, 0.1 + random.nextDouble() * 0.17,
                (high ? 1 : 1.7) + random.nextDouble() * 1.6);
        if (random.nextDouble() < GRAINS) {
            level.addParticle(grain, true, at.x, ground + 0.2, at.z, jitter(0.1), 0.12 + up * 0.012, jitter(0.1));
        }
    }

    /** A charge throws up far more: a low bank rolling ahead of the mouth, and a ring billowing off the whole rim. */
    void aroundMouth(Vec3 position, Vec3 ahead, float opening, double risen) {
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        // The middle of the mouth starts below the sand and comes up with the worm.
        double middle = position.y + width * Mth.lerp(risen, -0.3, 0.25);
        int puffs = Mth.ceil(MOUTH_PUFFS * amount * opening);
        for (int i = 0; i < puffs; i++) {
            double size = 0.12 + random.nextDouble() * 0.15;
            if (random.nextBoolean()) {
                // Kept low, so the teeth still show above it.
                double across = random.nextDouble() - 0.5;
                Vec3 at = position.add(ahead.scale(width * (0.5 + random.nextDouble() * 0.42))).add(side.scale(across * width * 1.15));
                Vec3 speed = ahead.scale(force * (1.6 + random.nextDouble() * 1.5))
                        .add(side.scale(Math.signum(across) * force * random.nextDouble() * 0.8))
                        .add(0, force * (0.15 + random.nextDouble() * 0.5), 0);
                haze(new Vec3(at.x, WormTerrain.ground(level, Mth.floor(at.x), Mth.floor(at.z)) + random.nextDouble() * width * 0.07, at.z), speed, size,
                        0.9 + random.nextDouble() * 1.1);
            } else {
                double angle = (random.nextDouble() - 0.5) * Math.PI * 1.25;
                double rim = width * 0.54;
                Vec3 at = position.add(ahead.scale(width * (0.34 + random.nextDouble() * 0.12))).add(side.scale(Math.sin(angle) * rim));
                if (middle + Math.cos(angle) * rim < position.y - width * 0.05) {
                    continue;
                }
                Vec3 speed = ahead.scale(-force * random.nextDouble() * 0.5)
                        .add(side.scale(Math.sin(angle) * force * (0.5 + random.nextDouble() * 0.9)))
                        .add(0, Math.cos(angle) * force * (0.5 + random.nextDouble() * 0.8), 0);
                haze(new Vec3(at.x, middle + Math.cos(angle) * rim, at.z), speed, size, 1 + random.nextDouble() * 1.3);
            }
        }
    }

    /** Dust rolling away from a hole where the body slides out of the sand or back into it. */
    void atHole(Vec3 place) {
        int puffs = Mth.ceil(6 * amount);
        for (int i = 0; i < puffs; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            double distance = width * (0.3 + random.nextDouble() * 0.25);
            Vec3 at = place.add(x * distance, 0, z * distance);
            haze(new Vec3(at.x, WormTerrain.ground(level, Mth.floor(at.x), Mth.floor(at.z)) + random.nextDouble() * width * 0.06, at.z),
                    new Vec3(x * force * 0.4, force * (0.2 + random.nextDouble() * 0.8), z * force * 0.4),
                    0.1 + random.nextDouble() * 0.15, 1.2 + random.nextDouble() * 1.4);
        }
    }

    /** Sand thrown up where a worm bursts out, pouring off it while it stands, and where it crashes back in. */
    void breach(Vec3 foot, Vec3 ahead, WormBreach shape, int time) {
        if (time > shape.gone() + 6) {
            return;
        }
        double head = shape.head(time);
        boolean leaving = head - WormEntity.BODY_LENGTH < 0.5;
        int bursts = time < shape.rise() ? 5 : !leaving ? 0 : time < shape.topples() ? 1 : 2;
        for (int i = 0; i < bursts; i++) {
            atHole(foot);
        }
        if (time < shape.rise()) {
            fountain(foot, 3);
        }
        if (time >= shape.lands() - 2) {
            // Where the head went in, the body pours in after it.
            Vec3 in = foot.add(ahead.scale(shape.landing() * width));
            for (int i = 0; i < 3; i++) {
                atHole(in);
            }
            if (time < shape.lands() + 8) {
                fountain(in, 6);
            }
        }
        double from = Math.max(0, head - WormEntity.BODY_LENGTH);
        double to = Math.min(shape.length(), head);
        if (to > from) {
            for (int i = 0; i < 10 * amount; i++) {
                Vec3 spot = shape.spot(Mth.lerp(random.nextDouble(), from, to));
                Vec3 at = foot.add(ahead.scale((spot.x + jitter(0.5)) * width)).add(new Vec3(-ahead.z, 0, ahead.x).scale(jitter(0.5) * width));
                level.addParticle(grain, true, at.x, foot.y + spot.y * width, at.z, 0, 0, 0);
                if (i % 5 == 0) {
                    haze(new Vec3(at.x, foot.y + spot.y * width, at.z), new Vec3(0, -force * 0.7, 0), 0.12 + random.nextDouble() * 0.15, 1 + random.nextDouble());
                }
            }
        }
    }

    private void fountain(Vec3 place, int puffs) {
        for (int i = 0; i < puffs; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = random.nextDouble() * 0.5;
            haze(place.add(Math.cos(angle) * out * width, 0, Math.sin(angle) * out * width),
                    new Vec3(Math.cos(angle) * force * 0.9, force * (2 + random.nextDouble() * 3.5), Math.sin(angle) * force * 0.9),
                    0.2 + random.nextDouble() * 0.25, 1.2 + random.nextDouble() * 1.4);
        }
    }

    private void haze(Vec3 at, Vec3 speed, double size, double seconds) {
        level.addParticle(new SandHazeOptions((float) (size * width), (int) (seconds * 20)), true, at.x, at.y, at.z,
                speed.x * PER_TICK, speed.y * PER_TICK, speed.z * PER_TICK);
    }

    private double jitter(double reach) {
        return (random.nextDouble() * 2 - 1) * reach;
    }
}
