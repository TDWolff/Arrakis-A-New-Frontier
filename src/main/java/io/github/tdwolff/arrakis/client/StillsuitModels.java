package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws worn suits with their own shapes instead of the usual armour. */
final class StillsuitModels {
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** Rebuilt whenever resources reload. */
    private static final Map<ModelLayerLocation, HumanoidModel<LivingEntity>> MODELS = new HashMap<>();

    private StillsuitModels() {}

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, event -> {
            for (EquipmentSlot slot : SLOTS) {
                event.registerLayerDefinition(layer(StillsuitItem.Kind.PATCHWORK, slot), () -> StillsuitShapes.patchwork(slot));
                event.registerLayerDefinition(layer(StillsuitItem.Kind.STILLSUIT, slot), () -> StillsuitShapes.stillsuit(slot));
            }
        });
        modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
            for (StillsuitItem.Kind kind : StillsuitItem.Kind.values()) {
                for (EquipmentSlot slot : SLOTS) {
                    MODELS.put(layer(kind, slot), new HumanoidModel<>(event.getEntityModels().bakeLayer(layer(kind, slot))));
                }
            }
        });
        modBus.addListener(RegisterClientExtensionsEvent.class, event -> ArrakisBlocks.SUITS.forEach(item -> event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> usual) {
                return MODELS.getOrDefault(layer(item.get().kind, slot), (HumanoidModel<LivingEntity>) usual);
            }
        }, item.get())));
    }

    private static ModelLayerLocation layer(StillsuitItem.Kind kind, EquipmentSlot slot) {
        return new ModelLayerLocation(Arrakis.id(kind.id), slot.getName());
    }
}
