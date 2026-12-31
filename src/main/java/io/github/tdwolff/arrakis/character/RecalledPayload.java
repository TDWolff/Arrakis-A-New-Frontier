package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** What a Mentat recalls. */
public record RecalledPayload(List<MentalPlace> places) implements CustomPacketPayload {
    public static final Type<RecalledPayload> TYPE = new Type<>(Arrakis.id("recalled"));
    public static final StreamCodec<ByteBuf, RecalledPayload> CODEC =
            MentalPlace.STREAM_CODEC.apply(ByteBufCodecs.list()).map(RecalledPayload::new, RecalledPayload::places);

    @Override
    public Type<RecalledPayload> type() {
        return TYPE;
    }
}
