package io.github.tdwolff.arrakis.storm;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/** The storm crossing the world a player is in, if there is one. */
public record StormPayload(Optional<Sandstorm> storm) implements CustomPacketPayload {
    public static final Type<StormPayload> TYPE = new Type<>(Arrakis.id("storm"));
    public static final StreamCodec<ByteBuf, StormPayload> CODEC =
            Sandstorm.STREAM_CODEC.apply(ByteBufCodecs::optional).map(StormPayload::new, StormPayload::storm);

    public void handle(IPayloadContext context) {
        Sandstorms.see(storm.orElse(null));
    }

    @Override
    public Type<StormPayload> type() {
        return TYPE;
    }
}
