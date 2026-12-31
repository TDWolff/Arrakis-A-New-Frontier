package io.github.tdwolff.arrakis.storm;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One storm: a wall of dust that crosses the land in a straight line, with a long stretch of flying sand behind it. Where
 * it is follows from the age of the world alone, so servers and players always agree.
 *
 * @param start   the age of the world when it was first seen coming
 * @param x       a place it reaches after exactly {@link #WARNING} ticks
 * @param heading the direction it travels in, in radians, where 0 is east
 */
public record Sandstorm(long start, double x, double z, float heading) {
    public static final int WARNING = 90 * 20;
    /** How long it takes to pass over someone standing still. */
    public static final int LASTS = 150 * 20;
    /** Blocks per tick. That is 8 a second, where a sprint is 5.6. */
    public static final double SPEED = 0.4;
    public static final double LENGTH = LASTS * SPEED;
    /** Long enough for the end of it to pass whoever strayed a little from where it was heading. */
    private static final int OVER = WARNING + LASTS + 40 * 20;
    private static final int DIES_DOWN = 15 * 20;

    /** Blocks from the front of the wall until the storm is at its full strength, and the same at its end. */
    private static final double THICKENS = 24;
    private static final double CLEARS = 40;
    /** From this strength on it is hard to breathe, and nothing can be heard over it. */
    public static final double FIERCE = 0.3;

    public static final StreamCodec<ByteBuf, Sandstorm> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Sandstorm::start, ByteBufCodecs.DOUBLE, Sandstorm::x, ByteBufCodecs.DOUBLE, Sandstorm::z,
            ByteBufCodecs.FLOAT, Sandstorm::heading, Sandstorm::new);

    /** Which way it blows. */
    public Vec3 direction() {
        return new Vec3(Math.cos(heading), 0, Math.sin(heading));
    }

    /** How many blocks a place lies behind the front of the wall. Less than 0 while the wall is still on its way there. */
    public double depth(double atX, double atZ, double time) {
        return (time - start - WARNING) * SPEED - (atX - x) * Math.cos(heading) - (atZ - z) * Math.sin(heading);
    }

    /** How hard it blows at a place, from 0 to 1. */
    public double strength(double atX, double atZ, double time) {
        double depth = depth(atX, atZ, time);
        return smooth(depth / THICKENS) * smooth((LENGTH - depth) / CLEARS) * remaining(time);
    }

    /** Falls from 1 to 0 as the whole storm dies down. */
    public double remaining(double time) {
        return smooth((start + OVER - time) / DIES_DOWN);
    }

    /** Whether it is gone everywhere. A time from before it began means that the world's age was changed. */
    public boolean isOver(long time) {
        return time >= start + OVER || time < start;
    }

    public static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
