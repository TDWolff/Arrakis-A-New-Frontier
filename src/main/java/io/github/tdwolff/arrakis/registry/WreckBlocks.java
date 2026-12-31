package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.wreck.LockerBlock;
import io.github.tdwolff.arrakis.wreck.ShipEngineBlock;
import io.github.tdwolff.arrakis.wreck.WingBladeBlock;
import io.github.tdwolff.arrakis.wreck.WreckPiece;
import io.github.tdwolff.arrakis.wreck.WreckStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What crashed ships are made of. */
public final class WreckBlocks {
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Arrakis.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Arrakis.MOD_ID);

    /** Still sound, and too tough for stone tools. */
    public static final DeferredBlock<Block> HULL = plate("hull_plating", MapColor.TERRACOTTA_WHITE);
    public static final DeferredBlock<Block> RUSTED_HULL = plate("rusted_hull_plating", MapColor.TERRACOTTA_ORANGE);
    public static final DeferredBlock<Block> PAINTED_HULL = plate("painted_hull_plating", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<Block> SCORCHED_HULL = plate("scorched_hull_plating", MapColor.COLOR_BLACK);
    /** The outside of the largest ships. */
    public static final DeferredBlock<Block> ARMOUR = plate("armour_plating", MapColor.TERRACOTTA_BLACK);
    public static final DeferredBlock<Block> DECK = plate("deck_plating", MapColor.COLOR_GRAY);
    public static final DeferredBlock<Block> WALL = plate("ship_wall", MapColor.TERRACOTTA_WHITE);
    /** An open girder. It can be seen through. */
    public static final DeferredBlock<Block> FRAME = add("hull_frame", metal(MapColor.COLOR_GRAY).noOcclusion()
            .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));
    public static final DeferredBlock<ShipEngineBlock> ENGINE = ArrakisBlocks.BLOCKS.registerBlock("ship_engine", ShipEngineBlock::new,
            metal(MapColor.COLOR_BLACK).noOcclusion());
    public static final DeferredBlock<WingBladeBlock> WING_BLADE = ArrakisBlocks.BLOCKS.registerBlock("wing_blade", WingBladeBlock::new,
            metal(MapColor.TERRACOTTA_WHITE).strength(2, 4).noOcclusion());
    public static final DeferredBlock<WingBladeBlock> PAINTED_WING_BLADE = ArrakisBlocks.BLOCKS.registerBlock("painted_wing_blade", WingBladeBlock::new,
            metal(MapColor.COLOR_ORANGE).strength(2, 4).noOcclusion());
    /** Dark blue, but it can be seen through. Like glass, it gives no shade. */
    public static final DeferredBlock<TransparentBlock> VIEWPORT = ArrakisBlocks.BLOCKS.registerBlock("ship_viewport", TransparentBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(5, 6).requiresCorrectToolForDrops().sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));
    /** Comes away with a stone pick, and is where hull scrap comes from. */
    public static final DeferredBlock<Block> LOOSE_PLATING = add("loose_plating",
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2, 4).requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<LockerBlock> LOCKER = ArrakisBlocks.BLOCKS.registerBlock("ship_locker", LockerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.5F).sound(SoundType.COPPER).noOcclusion());

    public static final DeferredHolder<StructureType<?>, StructureType<WreckStructure>> STRUCTURE =
            STRUCTURES.register("wreck", () -> () -> WreckStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("wreck", () -> (StructurePieceType.ContextlessType) WreckPiece::new);

    static {
        ArrakisBlocks.ITEMS.registerSimpleBlockItem("ship_locker", LOCKER);
        ArrakisBlocks.ITEMS.registerSimpleBlockItem("ship_viewport", VIEWPORT);
        ArrakisBlocks.ITEMS.registerSimpleBlockItem("ship_engine", ENGINE);
        ArrakisBlocks.ITEMS.registerSimpleBlockItem("wing_blade", WING_BLADE);
        ArrakisBlocks.ITEMS.registerSimpleBlockItem("painted_wing_blade", PAINTED_WING_BLADE);
    }

    private WreckBlocks() {}

    private static DeferredBlock<Block> plate(String name, MapColor colour) {
        return add(name, metal(colour));
    }

    private static BlockBehaviour.Properties metal(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(5, 6).requiresCorrectToolForDrops().sound(SoundType.COPPER);
    }

    private static DeferredBlock<Block> add(String name, BlockBehaviour.Properties properties) {
        DeferredBlock<Block> block = ArrakisBlocks.BLOCKS.registerSimpleBlock(name, properties);
        ArrakisBlocks.ITEMS.registerSimpleBlockItem(name, block);
        return block;
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }
}
