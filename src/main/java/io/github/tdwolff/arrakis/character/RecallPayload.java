package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when a Mentat starts to focus. The answer is a {@link RecalledPayload}. */
public record RecallPayload() implements CustomPacketPayload {
    public static final Type<RecallPayload> TYPE = new Type<>(Arrakis.id("recall"));
    public static final StreamCodec<ByteBuf, RecallPayload> CODEC = StreamCodec.unit(new RecallPayload());

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && Characters.of(player) instanceof Character character
                && character.background() == Background.MENTAT) {
            context.reply(new RecalledPayload(Recollection.of(player)));
        }
    }

    @Override
    public Type<RecallPayload> type() {
        return TYPE;
    }
}
