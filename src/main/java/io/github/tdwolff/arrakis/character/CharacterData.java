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
 * @param collectors the dew collectors they have put up, oldest first
 */
public record CharacterData(Optional<Character> character, boolean asking, List<GlobalPos> collectors) {
    private static final int MAX_COLLECTORS = 16;

    public static final CharacterData NONE = new CharacterData(Optional.empty(), false, List.of());

    public static final Codec<CharacterData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Character.CODEC.optionalFieldOf("character").forGetter(CharacterData::character),
            Codec.BOOL.optionalFieldOf("asking", false).forGetter(CharacterData::asking),
            GlobalPos.CODEC.listOf().optionalFieldOf("collectors", List.of()).forGetter(CharacterData::collectors)
    ).apply(instance, CharacterData::new));

    /** The places are only for the server to know. */
    public static final StreamCodec<ByteBuf, CharacterData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Character.STREAM_CODEC), CharacterData::character, ByteBufCodecs.BOOL, CharacterData::asking,
            (character, asking) -> new CharacterData(character, asking, List.of()));

    CharacterData ask() {
        return new CharacterData(Optional.empty(), true, collectors);
    }

    CharacterData answer(Character character) {
        return new CharacterData(Optional.of(character), false, collectors);
    }

    CharacterData withCollector(GlobalPos place) {
        List<GlobalPos> places = new ArrayList<>(collectors);
        places.remove(place);
        places.add(place);
        return new CharacterData(character, asking, List.copyOf(places.subList(Math.max(0, places.size() - MAX_COLLECTORS), places.size())));
    }

    CharacterData withoutCollector(GlobalPos place) {
        return new CharacterData(character, asking, collectors.stream().filter(other -> !other.equals(place)).toList());
    }
}
