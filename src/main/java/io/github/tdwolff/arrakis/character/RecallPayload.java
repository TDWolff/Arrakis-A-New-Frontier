package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.WeakHashMap;

/** Sent when a Mentat starts to focus. The answer is a {@link RecalledPayload}. */
public record RecallPayload() implements CustomPacketPayload {
    public static final Type<RecallPayload> TYPE = new Type<>(Arrakis.id("recall"));
    public static final StreamCodec<ByteBuf, RecallPayload> CODEC = StreamCodec.unit(new RecallPayload());

    /** Working it out means searching a lot of land, so asking again within a second gets the same answer. */
    private static final int REMEMBERED_TICKS = 20;
    private static final Map<ServerPlayer, Answer> ANSWERS = new WeakHashMap<>();

    private record Answer(int time, RecalledPayload payload) {}

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && Characters.of(player) instanceof Character character
                && character.background() == Background.MENTAT) {
            Answer last = ANSWERS.get(player);
            int now = player.server.getTickCount();
            if (last == null || now - last.time >= REMEMBERED_TICKS || now < last.time) {
                last = new Answer(now, new RecalledPayload(Recollection.of(player)));
                ANSWERS.put(player, last);
            }
            context.reply(last.payload);
        }
    }

    @Override
    public Type<RecallPayload> type() {
        return TYPE;
    }
}
