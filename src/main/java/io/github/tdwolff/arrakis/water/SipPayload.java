package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when a player presses the key to sip from the stilltent they are in, and from their stillsuit. */
public record SipPayload() implements CustomPacketPayload {
    public static final Type<SipPayload> TYPE = new Type<>(Arrakis.id("sip"));
    public static final StreamCodec<ByteBuf, SipPayload> CODEC = StreamCodec.unit(new SipPayload());

    public void handle(IPayloadContext context) {
        Player player = context.player();
        if (Stilltent.sip(player) + StillsuitItem.sip(player) > 0) {
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.4F, 1.3F);
        }
    }

    @Override
    public Type<SipPayload> type() {
        return TYPE;
    }
}
