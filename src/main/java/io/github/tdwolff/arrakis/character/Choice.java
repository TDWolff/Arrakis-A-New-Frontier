package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/** One answer to one of the questions in the character builder. */
public interface Choice extends StringRepresentable {
    /** Which question it answers, as used in translation keys. */
    String group();

    /** One letter for each perk: + helps, - hurts, ~ does nothing until a later update. */
    String perks();

    default Component title() {
        return Component.translatable(key());
    }

    default Component text() {
        return Component.translatable(key() + ".text");
    }

    default Component perk(int index) {
        var text = Component.translatable(key() + ".perk" + (index + 1));
        return perks().charAt(index) == '~' ? Component.translatable("character.arrakis.later", text) : text;
    }

    default ResourceLocation icon(Character character) {
        return Arrakis.id("character/" + getSerializedName());
    }

    private String key() {
        return "character.arrakis." + group() + "." + getSerializedName();
    }
}
