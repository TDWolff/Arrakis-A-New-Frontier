package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/** The spice blow under way in the world a player is in, if there is one. */
public record SpicePayload(Optional<SpiceBlow> blow) implements CustomPacketPayload {
    public static final Type<SpicePayload> TYPE = new Type<>(Arrakis.id("spice_blow"));
    public static final StreamCodec<ByteBuf, SpicePayload> CODEC =
            SpiceBlow.STREAM_CODEC.apply(ByteBufCodecs::optional).map(SpicePayload::new, SpicePayload::blow);

    public void handle(IPayloadContext context) {
        SpiceBlows.see(blow.orElse(null));
    }

    @Override
    public Type<SpicePayload> type() {
        return TYPE;
    }
}
