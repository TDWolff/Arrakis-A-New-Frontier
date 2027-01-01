package io.github.tdwolff.arrakis.registry;

import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** What a spice blow leaves behind. */
public final class SpiceBlocks {
    /** Cannot be carried, so there is no item for it. Only blows make it. */
    public static final DeferredBlock<Block> SPICE_SAND = ArrakisBlocks.BLOCKS.register("spice_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFF9E5024), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND).mapColor(MapColor.COLOR_ORANGE)));

    public static final DeferredItem<Item> SPICE = ArrakisBlocks.ITEMS.registerSimpleItem("spice");

    private SpiceBlocks() {}

    /** Loads this class, which adds to the registers of {@link ArrakisBlocks}. */
    public static void register(IEventBus modBus) {}
}
