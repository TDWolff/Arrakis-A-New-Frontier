package io.github.tdwolff.arrakis.spice;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/** How much gas was down there. */
public enum SpiceSize implements StringRepresentable {
    SMALL("small", 4, 6, 15, 45, 35, 0.4),
    MEDIUM("medium", 9, 12, 25, 90, 55, 0.7),
    /** Only in the Deep Desert, and the only one with a shockwave. */
    LARGE("large", 17, 21, 45, 170, 90, 1);

    public static final StreamCodec<ByteBuf, SpiceSize> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(SpiceSize::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), SpiceSize::ordinal);

    /** Mediums are rare, wherever they are. */
    private static final double MEDIUM_CHANCE = 0.12;
    private static final double LARGE_CHANCE = 0.4;

    private final String name;
    /** Blocks from the middle to the edge of the sand that goes up. */
    public final int narrowest;
    public final int widest;
    /** How many blocks above the sand are still deadly. */
    public final int reach;
    /** Height of the plume, and how many ticks it stands. */
    public final int plume;
    public final int plumeTicks;
    /** How hard it shakes the land and how far that is felt, where a large one is 1. */
    public final double power;

    SpiceSize(String name, int narrowest, int widest, int reach, int plume, int plumeSeconds, double power) {
        this.name = name;
        this.narrowest = narrowest;
        this.widest = widest;
        this.reach = reach;
        this.plume = plume;
        plumeTicks = plumeSeconds * 20;
        this.power = power;
    }

    public static SpiceSize pick(RandomSource random, boolean deepDesert) {
        double roll = random.nextDouble();
        if (roll < MEDIUM_CHANCE) {
            return MEDIUM;
        }
        return deepDesert && roll < MEDIUM_CHANCE + LARGE_CHANCE ? LARGE : SMALL;
    }

    public static SpiceSize byName(String name) {
        for (SpiceSize size : values()) {
            if (size.name.equals(name)) {
                return size;
            }
        }
        return MEDIUM;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
