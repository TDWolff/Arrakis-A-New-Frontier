package io.github.tdwolff.arrakis.registry;

import com.mojang.serialization.Codec;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.water.DewCollectorBlock;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.DewFlaskItem;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import io.github.tdwolff.arrakis.worm.ThumperBlock;
import io.github.tdwolff.arrakis.worm.ThumperBlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ArrakisBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Arrakis.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Arrakis.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Arrakis.MOD_ID);

    public static final DeferredBlock<Block> DUNE_SAND = BLOCKS.register("dune_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFFD2A062), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredBlock<Block> DESERT_ROCK = BLOCKS.registerSimpleBlock("desert_rock", rock());
    public static final DeferredBlock<Block> DARK_DESERT_ROCK = BLOCKS.registerSimpleBlock("dark_desert_rock", rock());

    public static final DeferredBlock<DewCollectorBlock> DEW_COLLECTOR = BLOCKS.registerBlock("dew_collector", DewCollectorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F).sound(SoundType.STONE).noOcclusion());

    public static final DeferredBlock<ThumperBlock> THUMPER = BLOCKS.registerBlock("thumper", ThumperBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1).sound(SoundType.METAL).noOcclusion());

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Arrakis.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DewCollectorBlockEntity>> DEW_COLLECTOR_ENTITY =
            BLOCK_ENTITIES.register("dew_collector", () -> BlockEntityType.Builder.of(DewCollectorBlockEntity::new, DEW_COLLECTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThumperBlockEntity>> THUMPER_ENTITY =
            BLOCK_ENTITIES.register("thumper", () -> BlockEntityType.Builder.of(ThumperBlockEntity::new, THUMPER.get()).build(null));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Arrakis.MOD_ID);
    /** Drinks left in a flask. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DRINKS = COMPONENTS.registerComponentType("drinks",
            builder -> builder.persistent(Codec.intRange(0, DewFlaskItem.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredItem<DewFlaskItem> DEW_FLASK =
            ITEMS.registerItem("dew_flask", DewFlaskItem::new, new Item.Properties().stacksTo(1));

    /** Half drops of caught water in the pocket of a stillsuit. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> POCKET = COMPONENTS.registerComponentType("pocket",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, Arrakis.MOD_ID);
    /** Every piece of both suits, from the helmet down. */
    public static final List<DeferredItem<StillsuitItem>> SUITS = new ArrayList<>();

    static {
        // As strong as leather and as chainmail.
        suit(StillsuitItem.Kind.PATCHWORK, SoundEvents.ARMOR_EQUIP_LEATHER, 15, 1, 3, 2, 1);
        suit(StillsuitItem.Kind.STILLSUIT, SoundEvents.ARMOR_EQUIP_CHAIN, 12, 2, 5, 4, 1);
        BLOCKS.getEntries().forEach(block -> ITEMS.registerSimpleBlockItem(block.getId().getPath(), block));
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.arrakis"))
                .icon(() -> DUNE_SAND.toStack())
                .displayItems((params, output) -> {
                    ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                    output.accept(DewFlaskItem.withDrinks(DEW_FLASK.toStack(), DewFlaskItem.CAPACITY));
                })
                .build());
    }

    private ArrakisBlocks() {}

    private static void suit(StillsuitItem.Kind kind, Holder<SoundEvent> sound, int enchantability, int helmet, int chest, int leggings, int boots) {
        var defense = Map.of(ArmorItem.Type.HELMET, helmet, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.LEGGINGS, leggings,
                ArmorItem.Type.BOOTS, boots, ArmorItem.Type.BODY, chest);
        var material = ARMOR_MATERIALS.register(kind.id, id -> new ArmorMaterial(defense, enchantability, sound, () -> Ingredient.EMPTY,
                List.of(new ArmorMaterial.Layer(id)), 0, 0));
        for (ArmorItem.Type type : List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS)) {
            SUITS.add(ITEMS.registerItem(kind.id + "_" + type.getName(), properties -> new StillsuitItem(kind, material, type, properties)));
        }
    }

    private static BlockBehaviour.Properties rock() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).mapColor(MapColor.TERRACOTTA_ORANGE);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        ARMOR_MATERIALS.register(modBus);
        TABS.register(modBus);
    }
}
