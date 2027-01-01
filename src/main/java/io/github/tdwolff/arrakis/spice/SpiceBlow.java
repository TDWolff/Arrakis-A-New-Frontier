package io.github.tdwolff.arrakis.spice;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Gas building up under the sand until it bursts. How hard it shakes follows from the age of the world alone, so servers
 * and players always agree.
 *
 * @param start the age of the world when the ground first stirred
 * @param burst the age of the world when it blows
 */
public record SpiceBlow(long start, long burst, int x, int z, int radius) {
    /** How long it usually takes to build up. */
    public static final int BUILDS = 5 * 60 * 20;
    /** How long the plume stands over it afterwards. */
    public static final int PLUME = 75 * 20;
    /** The rumbling is decided anew this often. */
    private static final int SPELL = 8 * 20;
    /** Just before it bursts the ground no longer stops shaking. */
    private static final int LAST_MOMENTS = 15 * 20;

    public static final StreamCodec<ByteBuf, SpiceBlow> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SpiceBlow::start, ByteBufCodecs.VAR_LONG, SpiceBlow::burst, ByteBufCodecs.VAR_INT, SpiceBlow::x,
            ByteBufCodecs.VAR_INT, SpiceBlow::z, ByteBufCodecs.VAR_INT, SpiceBlow::radius, SpiceBlow::new);

    public boolean hasBurst(double time) {
        return time >= burst;
    }

    /** Whether nothing is left to see of it. A time from before it began means that the world's age was changed. */
    public boolean isOver(long time) {
        return time >= burst + PLUME || time < start;
    }

    /** How hard the ground shakes, from 0 to 1. It comes and goes, more often and harder as the end comes closer. */
    public double rumble(double time) {
        if (time < start || hasBurst(time)) {
            return 0;
        }
        double built = (time - start) / (burst - start);
        double left = burst - time;
        if (left < LAST_MOMENTS) {
            return Mth.lerp(left / LAST_MOMENTS, 1, 0.7);
        }
        long spell = (long) ((time - start) / SPELL);
        double chance = (Mth.murmurHash3Mixer((int) (start * 31 + spell)) >>> 1) / (double) Integer.MAX_VALUE;
        if (chance > 0.35 + 0.5 * built) {
            return 0;
        }
        double part = (time - start) / SPELL - spell;
        return Math.sin(part * Math.PI) * (0.15 + 0.55 * built);
    }

    public double distance(double atX, double atZ) {
        return Math.hypot(atX - x - 0.5, atZ - z - 0.5);
    }

    /** Whether someone here is caught in it. */
    public boolean reaches(double atX, double atZ) {
        return distance(atX, atZ) <= radius;
    }
}
