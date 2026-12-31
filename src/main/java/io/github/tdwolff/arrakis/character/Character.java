package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.WaterJugItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Who a player is. */
public record Character(Homeworld homeworld, Background background, Allegiance allegiance, Look look) {
    public static final Character DEFAULT = new Character(Homeworld.ARRAKIS, Background.SWORDMASTER, Allegiance.UNALIGNED, Look.NEWCOMER);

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
}
