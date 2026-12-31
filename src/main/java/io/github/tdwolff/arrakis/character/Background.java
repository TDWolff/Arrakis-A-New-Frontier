package io.github.tdwolff.arrakis.character;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** What a character trained as. Permanent. */
public enum Background implements Choice {
    SWORDMASTER("swordmaster", "++"),
    MENTAT("mentat", "+~"),
    BENE_GESSERIT("bene_gesserit", "++"),
    TROOPER("trooper", "+-"),
    PLANETOLOGIST("planetologist", "++");

    private final String id;
    private final String perks;

    Background(String id, String perks) {
        this.id = id;
        this.perks = perks;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** A Swordmaster is shown with the knife they would carry. */
    @Override
    public ResourceLocation icon(Character character) {
        return this == SWORDMASTER ? BuiltInRegistries.ITEM.getKey(character.knife()).withPrefix("item/") : Choice.super.icon(character);
    }

    @Override
    public String group() {
        return "background";
    }

    @Override
    public String perks() {
        return perks;
    }
}
