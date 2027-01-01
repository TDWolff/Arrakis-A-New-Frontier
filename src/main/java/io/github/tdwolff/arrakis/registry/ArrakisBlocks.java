package io.github.tdwolff.arrakis.registry;

import com.mojang.serialization.Codec;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.nature.LooseStoneBlock;
import io.github.tdwolff.arrakis.nature.ScrubBushBlock;
import io.github.tdwolff.arrakis.tent.StilltentItem;
import io.github.tdwolff.arrakis.water.DewCollectorBlock;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.WaterJugItem;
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
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ArrakisBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Arrakis.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Arrakis.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Arrakis.MOD_ID);

    public static final DeferredBlock<Block> DUNE_SAND = BLOCKS.register("dune_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFFD2A062), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    /** Packed so tightly that it drums under anyone who crosses it. Steps themselves are kept quiet, so that they don't get in the way. */
    public static final DeferredBlock<Block> DRUM_SAND = BLOCKS.register("drum_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFFB0654A), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND).mapColor(MapColor.TERRACOTTA_RED)
                    .sound(new DeferredSoundType(0.35F, 1, () -> SoundEvents.SAND_BREAK, () -> SoundEvents.SAND_STEP, () -> SoundEvents.SAND_PLACE,
                            () -> SoundEvents.SAND_HIT, () -> SoundEvents.SAND_FALL))));
    public static final DeferredBlock<Block> DESERT_ROCK = BLOCKS.registerSimpleBlock("desert_rock", rock());
    public static final DeferredBlock<Block> DARK_DESERT_ROCK = BLOCKS.registerSimpleBlock("dark_desert_rock", rock());

    public static final DeferredBlock<DewCollectorBlock> DEW_COLLECTOR = BLOCKS.registerBlock("dew_collector", DewCollectorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F).sound(SoundType.STONE).noOcclusion());

    public static final DeferredBlock<ThumperBlock> THUMPER = BLOCKS.registerBlock("thumper", ThumperBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<ScrubBushBlock> SCRUB_BUSH = BLOCKS.registerBlock("scrub_bush", ScrubBushBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.2F).sound(SoundType.GRASS).noCollission()
                    .noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<LooseStoneBlock> LOOSE_STONE = BLOCKS.registerBlock("loose_stone", LooseStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).instabreak().sound(SoundType.STONE).noCollission()
                    .noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<Item> DESERT_FIBRE = ITEMS.registerSimpleItem("desert_fibre");
    /** Two points of nutrition fill one drumstick, so these give half of one and one and a half. */
    public static final DeferredItem<Item> RAW_MOUSE = ITEMS.registerSimpleItem("raw_mouse",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).build()));
    public static final DeferredItem<Item> COOKED_MOUSE = ITEMS.registerSimpleItem("cooked_mouse",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build()));
    /** Daggers: quicker than a sword, but they hit less hard and reach half a block less. */
    public static final DeferredItem<SwordItem> FREMEN_CRYSKNIFE = crysknife("fremen_crysknife");
    public static final DeferredItem<SwordItem> OFFWORLD_CRYSKNIFE = crysknife("offworld_crysknife");
    public static final DeferredItem<DeferredSpawnEggItem> DESERT_MOUSE_SPAWN_EGG = ITEMS.registerItem("desert_mouse_spawn_egg",
            properties -> new DeferredSpawnEggItem(ArrakisEntities.DESERT_MOUSE, 0xC79A62, 0x4A3322, properties));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Arrakis.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DewCollectorBlockEntity>> DEW_COLLECTOR_ENTITY =
            BLOCK_ENTITIES.register("dew_collector", () -> BlockEntityType.Builder.of(DewCollectorBlockEntity::new, DEW_COLLECTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThumperBlockEntity>> THUMPER_ENTITY =
            BLOCK_ENTITIES.register("thumper", () -> BlockEntityType.Builder.of(ThumperBlockEntity::new, THUMPER.get()).build(null));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Arrakis.MOD_ID);
    /** Drinks left in a jug. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DRINKS = COMPONENTS.registerComponentType("drinks",
            builder -> builder.persistent(Codec.intRange(0, WaterJugItem.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredItem<WaterJugItem> WATER_JUG =
            ITEMS.registerItem("water_jug", WaterJugItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<StilltentItem> STILLTENT =
            ITEMS.registerItem("stilltent", StilltentItem::new, new Item.Properties().stacksTo(1));

    /** Half drops of caught water in the pocket of a stillsuit. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> POCKET = COMPONENTS.registerComponentType("pocket",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, Arrakis.MOD_ID);
    /** Every piece of both suits, from the helmet down. */
    public static final List<DeferredItem<StillsuitItem>> SUITS = new ArrayList<>();

    static {
        // Flasks from before the jug replaced them turn into jugs.
        ITEMS.addAlias(Arrakis.id("dew_flask"), Arrakis.id("water_jug"));
        // As strong as leather and as chainmail.
        suit(StillsuitItem.Kind.PATCHWORK, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.LEATHER), 15, 1, 3, 2, 1);
        suit(StillsuitItem.Kind.STILLSUIT, SoundEvents.ARMOR_EQUIP_CHAIN, () -> Ingredient.EMPTY, 12, 2, 5, 4, 1);
        BLOCKS.getEntries().forEach(block -> ITEMS.registerSimpleBlockItem(block.getId().getPath(), block));
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.arrakis"))
                .icon(() -> DUNE_SAND.toStack())
                .displayItems((params, output) -> {
                    ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                    output.accept(WaterJugItem.withDrinks(WATER_JUG.toStack(), WaterJugItem.CAPACITY));
                })
                .build());
    }

    private ArrakisBlocks() {}

    private static DeferredItem<SwordItem> crysknife(String name) {
        return ITEMS.registerItem(name, properties -> new SwordItem(Tiers.IRON, properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.8, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(Arrakis.id("dagger_reach"), -0.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build())));
    }

    private static void suit(StillsuitItem.Kind kind, Holder<SoundEvent> sound, Supplier<Ingredient> repair, int enchantability,
                             int helmet, int chest, int leggings, int boots) {
        var defense = Map.of(ArmorItem.Type.HELMET, helmet, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.LEGGINGS, leggings,
                ArmorItem.Type.BOOTS, boots, ArmorItem.Type.BODY, chest);
        var material = ARMOR_MATERIALS.register(kind.id, id -> new ArmorMaterial(defense, enchantability, sound, repair,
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
