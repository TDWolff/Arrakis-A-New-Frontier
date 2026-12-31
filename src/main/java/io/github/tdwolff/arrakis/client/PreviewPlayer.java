package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Look;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;

/** A stand-in for the player in the character builder, with their own skin. It is never added to the world. */
final class PreviewPlayer extends RemotePlayer {
    private final AbstractClientPlayer original;
    private boolean spiceTouched;

    PreviewPlayer(ClientLevel level, AbstractClientPlayer original) {
        super(level, original.getGameProfile());
        this.original = original;
    }

    void show(Character character, boolean withKnife) {
        spiceTouched = character.look() == Look.SPICE_TOUCHED;
        setItemSlot(EquipmentSlot.MAINHAND, withKnife ? character.kit().stream().filter(stack -> stack.is(character.knife())).findFirst().orElse(ItemStack.EMPTY) : ItemStack.EMPTY);
    }

    boolean isSpiceTouched() {
        return spiceTouched;
    }

    @Override
    public PlayerSkin getSkin() {
        return original.getSkin();
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        return original.isModelPartShown(part);
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }
}
