package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.ChooseCharacterPayload;
import io.github.tdwolff.arrakis.character.RecallPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Opens the character builder when the server asks for it, and lets a Mentat focus. */
final class CharacterClient {
    /** Ticks to wait for the server to take in an answer before asking again. */
    private static final int ANSWER_TICKS = 60;
    /** Slower than this counts as standing still, in blocks per tick. */
    private static final double STILL = 0.01;

    /** Kept while the screen is closed, such as for the pause menu. */
    private static Character draft = Character.DEFAULT;
    private static int step;
    private static int answered;

    private CharacterClient() {}

    static void tick(Minecraft minecraft, KeyMapping focusKey) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            draft = Character.DEFAULT;
            step = 0;
            answered = 0;
            MentalMap.forget();
            return;
        }
        answered = Math.max(0, answered - 1);
        if (Characters.isAsking(player)) {
            if (minecraft.screen == null && minecraft.getOverlay() == null && answered == 0) {
                minecraft.setScreen(new CharacterScreen(draft, step, CharacterClient::answer));
            }
        } else {
            answered = 0;
        }
        Character character = Characters.of(player);
        boolean mentat = character != null && character.background() == Background.MENTAT;
        boolean focusing = mentat && minecraft.screen == null && focusKey.isDown()
                && player.getDeltaMovement().horizontalDistance() < STILL && player.onGround();
        if (MentalMap.tick(focusing)) {
            PacketDistributor.sendToServer(new RecallPayload());
        }
    }

    static void keepDraft(Character character, int step) {
        draft = character;
        CharacterClient.step = step;
    }

    private static void answer(Character character) {
        answered = ANSWER_TICKS;
        keepDraft(Character.DEFAULT, 0);
        Minecraft.getInstance().setScreen(null);
        PacketDistributor.sendToServer(new ChooseCharacterPayload(character));
    }
}
