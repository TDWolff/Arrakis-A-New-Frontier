package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.farm.DampCropBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Damp sand and what grows in it. None of it can be carried, so there are no items for it. */
public final class FarmBlocks {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Arrakis.MOD_ID);

    public static final DeferredBlock<DampSandBlock> DAMP_SAND = ArrakisBlocks.BLOCKS.registerBlock("damp_sand", DampSandBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.SAND).mapColor(MapColor.TERRACOTTA_BROWN));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DampSandBlockEntity>> DAMP_SAND_ENTITY =
            BLOCK_ENTITIES.register("damp_sand", () -> BlockEntityType.Builder.of(DampSandBlockEntity::new, DAMP_SAND.get()).build(null));

    public static final DeferredBlock<DampCropBlock> SAND_TUBER_CROP = ArrakisBlocks.BLOCKS.registerBlock("sand_tuber_crop",
            properties -> new DampCropBlock(false, properties), crop());
    public static final DeferredBlock<DampCropBlock> SCRUB_CUTTING = ArrakisBlocks.BLOCKS.registerBlock("scrub_cutting",
            properties -> new DampCropBlock(true, properties), crop());

    private FarmBlocks() {}

    private static BlockBehaviour.Properties crop() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).instabreak().sound(SoundType.GRASS).noCollission()
                .noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
    }
}
