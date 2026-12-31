package io.github.tdwolff.arrakis.character;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.function.IntFunction;

/**
 * Something a Mentat can recall: what it is, which way it lies and roughly how far.
 *
 * @param bearing the direction it lies in, as a yaw in degrees
 */
public record MentalPlace(Kind kind, float bearing, Distance distance) {
    public enum Kind {
        ROCKS("rocks", 0xD98A5C), HOME("home", 0xF3DCB4), COLLECTOR("collector", 0x5FD0D8),
        DEEP_DESERT("deep_desert", 0xB7A0E0), EDGE("edge", 0xB7A0E0),
        SMALL_WRECK("small_wreck", 0xA9BCC8), MEDIUM_WRECK("medium_wreck", 0xA9BCC8), LARGE_WRECK("large_wreck", 0xA9BCC8);

        private static final IntFunction<Kind> BY_ID = ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

        public final String id;
        public final int colour;

        Kind(String id, int colour) {
            this.id = id;
            this.colour = colour;
        }
    }

    /** Rough distances. The nearer a place, the bigger its mark. */
    public enum Distance {
        CLOSE("close", 100, 9), NOT_FAR("not_far", 300, 7), LONG_WALK("long_walk", 800, 6), FAR("far", 2000, 5), VERY_FAR("very_far", Double.MAX_VALUE, 4);

        private static final IntFunction<Distance> BY_ID = ByIdMap.continuous(Distance::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

        public final String id;
        private final double upTo;
        public final int mark;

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

    public static final StreamCodec<ByteBuf, MentalPlace> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(Kind.BY_ID, Kind::ordinal), MentalPlace::kind, ByteBufCodecs.FLOAT, MentalPlace::bearing,
            ByteBufCodecs.idMapper(Distance.BY_ID, Distance::ordinal), MentalPlace::distance, MentalPlace::new);
}
