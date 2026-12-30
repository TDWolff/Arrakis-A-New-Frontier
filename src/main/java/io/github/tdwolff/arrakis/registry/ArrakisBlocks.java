package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ArrakisBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Arrakis.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Arrakis.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Arrakis.MOD_ID);

    public static final DeferredBlock<Block> DUNE_SAND = BLOCKS.register("dune_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFFD2A062), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredBlock<Block> DESERT_ROCK = BLOCKS.registerSimpleBlock("desert_rock", rock());
    public static final DeferredBlock<Block> DARK_DESERT_ROCK = BLOCKS.registerSimpleBlock("dark_desert_rock", rock());

    static {
        BLOCKS.getEntries().forEach(block -> ITEMS.registerSimpleBlockItem(block.getId().getPath(), block));
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.arrakis"))
                .icon(() -> DUNE_SAND.toStack())
                .displayItems((params, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                .build());
    }

    private ArrakisBlocks() {}

    private static BlockBehaviour.Properties rock() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).mapColor(MapColor.TERRACOTTA_ORANGE);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
