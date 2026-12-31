package io.github.tdwolff.arrakis.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.WaterJugItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Who a player is, and what that changes. */
public record Character(Homeworld homeworld, Background background, Allegiance allegiance, Look look) {
    public static final Character DEFAULT = new Character(Homeworld.ARRAKIS, Background.SWORDMASTER, Allegiance.UNALIGNED, Look.NEWCOMER);

    public static final Codec<Character> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StringRepresentable.fromEnum(Homeworld::values).fieldOf("homeworld").forGetter(Character::homeworld),
            StringRepresentable.fromEnum(Background::values).fieldOf("background").forGetter(Character::background),
            StringRepresentable.fromEnum(Allegiance::values).fieldOf("allegiance").forGetter(Character::allegiance),
            StringRepresentable.fromEnum(Look::values).fieldOf("look").forGetter(Character::look)
    ).apply(instance, Character::new));
    public static final StreamCodec<ByteBuf, Character> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Fremen, and anyone born on Arrakis, carry the desert's own knife. */
    public Item knife() {
        return (allegiance == Allegiance.FREMEN || homeworld == Homeworld.ARRAKIS ? ArrakisBlocks.FREMEN_CRYSKNIFE : ArrakisBlocks.OFFWORLD_CRYSKNIFE).get();
    }

    /** What they carry when they arrive. */
    public List<ItemStack> kit() {
        List<ItemStack> kit = new ArrayList<>();
        if (background == Background.SWORDMASTER) {
            kit.add(new ItemStack(knife()));
        }
        if (homeworld == Homeworld.CALADAN) {
            kit.add(WaterJugItem.withDrinks(ArrakisBlocks.WATER_JUG.toStack(), WaterJugItem.CAPACITY));
        } else if (homeworld == Homeworld.TRADER) {
            kit.add(new ItemStack(Items.STICK, 12));
            kit.add(ArrakisBlocks.DESERT_FIBRE.toStack(12));
            kit.add(new ItemStack(Items.LEATHER, 6));
        }
        return kit;
    }

    /** How fast they lose water, where 1 is usual. */
    public double waterUse() {
        return switch (homeworld) {
            case ARRAKIS -> 0.85;
            case GIEDI_PRIME -> 1.1;
            default -> 1;
        };
    }

    /** How fast the sun heats them up, where 1 is usual. */
    public double heatGain() {
        return homeworld == Homeworld.CALADAN ? 1.2 : 1;
    }

    /** How loud their steps are to worms, where 1 is usual. */
    public double noise() {
        return background == Background.BENE_GESSERIT ? 0.75 : 1;
    }

    public Character withLook(Look look) {
        return new Character(homeworld, background, allegiance, look);
    }
}
