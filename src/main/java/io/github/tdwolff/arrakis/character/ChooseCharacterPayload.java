package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when a player finishes the character builder. */
public record ChooseCharacterPayload(Character character) implements CustomPacketPayload {
    public static final Type<ChooseCharacterPayload> TYPE = new Type<>(Arrakis.id("choose_character"));
    public static final StreamCodec<ByteBuf, ChooseCharacterPayload> CODEC =
            Character.STREAM_CODEC.map(ChooseCharacterPayload::new, ChooseCharacterPayload::character);

    public void handle(IPayloadContext context) {
        // Only counts when the question is open, so nobody can change their origin by themselves.
        if (Characters.isAsking(context.player())) {
            Characters.choose(context.player(), character);
        }
    }

    @Override
    public Type<ChooseCharacterPayload> type() {
        return TYPE;
    }
}
