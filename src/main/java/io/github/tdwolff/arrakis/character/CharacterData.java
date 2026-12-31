package io.github.tdwolff.arrakis.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What is saved about a player's character. It outlives death.
 *
 * @param character  who they are, once they have said
 * @param asking     whether the builder should be open. Nothing can hurt them until they answer
 * @param kitGiven   whether they have had their starting items, which come only once
 * @param collectors the dew collectors they have put up, oldest first
 */
public record CharacterData(Optional<Character> character, boolean asking, boolean kitGiven, List<GlobalPos> collectors) {
    private static final int MAX_COLLECTORS = 16;

    public static final CharacterData NONE = new CharacterData(Optional.empty(), false, false, List.of());

    public static final Codec<CharacterData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Character.CODEC.optionalFieldOf("character").forGetter(CharacterData::character),
            Codec.BOOL.optionalFieldOf("asking", false).forGetter(CharacterData::asking),
            Codec.BOOL.optionalFieldOf("kit_given", false).forGetter(CharacterData::kitGiven),
            GlobalPos.CODEC.listOf().optionalFieldOf("collectors", List.of()).forGetter(CharacterData::collectors)
    ).apply(instance, CharacterData::new));

    /** The places are only for the server to know. */
    public static final StreamCodec<ByteBuf, CharacterData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Character.STREAM_CODEC), CharacterData::character, ByteBufCodecs.BOOL, CharacterData::asking,
            ByteBufCodecs.BOOL, CharacterData::kitGiven, (character, asking, kitGiven) -> new CharacterData(character, asking, kitGiven, List.of()));

    CharacterData ask() {
        return new CharacterData(Optional.empty(), true, kitGiven, collectors);
    }

    CharacterData answer(Character character) {
        return new CharacterData(Optional.of(character), false, true, collectors);
    }

    CharacterData withCollector(GlobalPos place) {
        List<GlobalPos> places = new ArrayList<>(collectors);
        places.remove(place);
        places.add(place);
        return new CharacterData(character, asking, kitGiven, List.copyOf(places.subList(Math.max(0, places.size() - MAX_COLLECTORS), places.size())));
    }

    CharacterData withoutCollector(GlobalPos place) {
        return new CharacterData(character, asking, kitGiven, collectors.stream().filter(other -> !other.equals(place)).toList());
    }
}
