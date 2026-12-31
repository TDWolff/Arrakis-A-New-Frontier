package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.gear.GlowglobeBlock;
import io.github.tdwolff.arrakis.gear.GlowglobeBlockEntity;
import io.github.tdwolff.arrakis.gear.SandTuberBlock;
import io.github.tdwolff.arrakis.gear.SandTuberItem;
import io.github.tdwolff.arrakis.gear.ThatchBedBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Salvage and what is made from it, our own tools, and food and light. */
public final class ArrakisGear {
    private static final DeferredRegister.Blocks BLOCKS = ArrakisBlocks.BLOCKS;
    private static final DeferredRegister.Items ITEMS = ArrakisBlocks.ITEMS;
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Arrakis.MOD_ID);

    /** Stones good enough for a tool head. */
    public static final TagKey<Item> TOOL_STONES = ItemTags.create(Arrakis.id("tool_stones"));

    public static final DeferredItem<Item> HULL_SCRAP = ITEMS.registerSimpleItem("hull_scrap");
    public static final DeferredItem<Item> SALVAGED_METAL = ITEMS.registerSimpleItem("salvaged_metal");
    public static final DeferredItem<Item> SEALING_RESIN = ITEMS.registerSimpleItem("sealing_resin");

    /** As good as Minecraft's stone and iron. */
    private static final Tier STONE = new SimpleTier(BlockTags.INCORRECT_FOR_STONE_TOOL, 131, 4, 1, 5, () -> Ingredient.of(TOOL_STONES));
    private static final Tier METAL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 6, 2, 14, () -> Ingredient.of(SALVAGED_METAL));

    public static final DeferredItem<PickaxeItem> STONE_PICK = pick("stone_pick", STONE);
    public static final DeferredItem<ShovelItem> STONE_SPADE = spade("stone_spade", STONE);
    /** Weaker than a crysknife, but as quick. */
    public static final DeferredItem<SwordItem> STONE_KNIFE = knife("stone_knife", STONE, 2);
    public static final DeferredItem<PickaxeItem> SALVAGED_PICK = pick("salvaged_pick", METAL);
    public static final DeferredItem<ShovelItem> SALVAGED_SPADE = spade("salvaged_spade", METAL);
    public static final DeferredItem<SwordItem> SALVAGED_KNIFE = knife("salvaged_knife", METAL, 2.5);

    public static final DeferredBlock<SandTuberBlock> SAND_TUBER_PLANT = BLOCKS.registerBlock("sand_tuber_plant", SandTuberBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(0.3F).sound(SoundType.GRASS).noCollission()
                    .noOcclusion().pushReaction(PushReaction.DESTROY));
    /** Two points of nutrition fill one drumstick. */
    public static final DeferredItem<SandTuberItem> SAND_TUBER = ITEMS.registerItem("sand_tuber", SandTuberItem::new,
            new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.3F).build()));
    public static final DeferredItem<Item> ROAST_TUBER = ITEMS.registerSimpleItem("roast_tuber",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));

    public static final DeferredBlock<TorchBlock> SCRUB_TORCH = BLOCKS.registerBlock("scrub_torch",
            properties -> new TorchBlock(ParticleTypes.FLAME, properties), torch());
    public static final DeferredBlock<WallTorchBlock> SCRUB_WALL_TORCH = BLOCKS.registerBlock("scrub_wall_torch",
            properties -> new WallTorchBlock(ParticleTypes.FLAME, properties), torch().lootFrom(SCRUB_TORCH));
    public static final DeferredItem<StandingAndWallBlockItem> SCRUB_TORCH_ITEM = ITEMS.registerItem("scrub_torch",
            properties -> new StandingAndWallBlockItem(SCRUB_TORCH.get(), SCRUB_WALL_TORCH.get(), properties, Direction.DOWN));

    public static final DeferredBlock<GlowglobeBlock> GLOWGLOBE = BLOCKS.registerBlock("glowglobe", GlowglobeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.3F).sound(SoundType.GLASS).lightLevel(state -> 15).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GlowglobeBlockEntity>> GLOWGLOBE_ENTITY =
            BLOCK_ENTITIES.register("glowglobe", () -> BlockEntityType.Builder.of(GlowglobeBlockEntity::new, GLOWGLOBE.get()).build(null));

    public static final DeferredBlock<ThatchBedBlock> THATCH_BED = BLOCKS.registerBlock("thatch_bed", ThatchBedBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BedItem> THATCH_BED_ITEM = ITEMS.registerItem("thatch_bed",
            properties -> new BedItem(THATCH_BED.get(), properties), new Item.Properties().stacksTo(1));

    static {
        ITEMS.registerSimpleBlockItem("glowglobe", GLOWGLOBE);
        ITEMS.registerSimpleBlockItem("sand_tuber_plant", SAND_TUBER_PLANT);
    }

    private ArrakisGear() {}

    private static BlockBehaviour.Properties torch() {
        return BlockBehaviour.Properties.of().noCollission().instabreak().lightLevel(state -> 14).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    private static DeferredItem<PickaxeItem> pick(String name, Tier tier) {
        return ITEMS.registerItem(name, properties -> new PickaxeItem(tier, properties.attributes(PickaxeItem.createAttributes(tier, 1, -2.8F))));
    }

    private static DeferredItem<ShovelItem> spade(String name, Tier tier) {
        return ITEMS.registerItem(name, properties -> new ShovelItem(tier, properties.attributes(ShovelItem.createAttributes(tier, 1.5F, -3))));
    }

    private static DeferredItem<SwordItem> knife(String name, Tier tier, double damage) {
        return ITEMS.registerItem(name, properties -> new SwordItem(tier, properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.8, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(Arrakis.id("dagger_reach"), -0.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build())));
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
    }
}
