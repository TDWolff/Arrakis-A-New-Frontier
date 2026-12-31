package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.CharacterData;
import io.github.tdwolff.arrakis.water.ThirstData;
import io.github.tdwolff.arrakis.worm.WormNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ArrakisAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Arrakis.MOD_ID);

    /** Saved with the player, so logging out does not silence them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<WormNoise>> WORM_NOISE = ATTACHMENTS.register(
            "worm_noise", () -> AttachmentType.builder(() -> new WormNoise()).serialize(WormNoise.CODEC)
                    .sync((holder, viewer) -> holder == viewer, WormNoise.STREAM_CODEC).build());

    /** Starts full, and again after death. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ThirstData>> THIRST = ATTACHMENTS.register(
            "thirst", () -> AttachmentType.builder(() -> new ThirstData()).serialize(ThirstData.CODEC)
                    .sync((holder, viewer) -> holder == viewer, ThirstData.STREAM_CODEC).build());

    /** Who a player is. Kept after death, and shown to everyone because of the eyes. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CharacterData>> CHARACTER = ATTACHMENTS.register(
            "character", () -> AttachmentType.builder(() -> CharacterData.NONE).serialize(CharacterData.CODEC).copyOnDeath()
                    .sync((holder, viewer) -> true, CharacterData.STREAM_CODEC).build());

    private ArrakisAttachments() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
