package io.github.tdwolff.arrakis.tent;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when someone who sits in a stilltent wants to sleep. */
public record SleepPayload() implements CustomPacketPayload {
    public static final Type<SleepPayload> TYPE = new Type<>(Arrakis.id("sleep_in_tent"));
    public static final StreamCodec<ByteBuf, SleepPayload> CODEC = StreamCodec.unit(new SleepPayload());

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof Stilltent tent) {
            tent.sleep(player);
        }
    }

    @Override
    public Type<SleepPayload> type() {
        return TYPE;
    }
}
