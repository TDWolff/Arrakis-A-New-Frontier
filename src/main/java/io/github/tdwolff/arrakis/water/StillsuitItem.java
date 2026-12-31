package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.text.DecimalFormat;
import java.util.List;

/** One piece of a suit that catches part of the water its wearer loses. The water collects in a pocket on the chest. */
public class StillsuitItem extends ArmorItem {
    public enum Kind {
        PATCHWORK("patchwork", 0.20, 0.07, 0.05, 0.40, 4, 5),
        STILLSUIT("stillsuit", 0.40, 0.12, 0.08, 0.75, 6, 15);

        public final String id;
        /** Share of the lost water caught by the helmet and chest together. Either alone catches nothing. */
        final double core;
        final double leggings;
        final double boots;
        /** Share caught with all four pieces of the same kind. */
        final double sealed;
        /** Half drops that fit in the pocket. */
        public final int pocket;
        public final int durability;

        Kind(String id, double core, double leggings, double boots, double sealed, int pocket, int durability) {
            this.id = id;
            this.core = core;
            this.leggings = leggings;
            this.boots = boots;
            this.sealed = sealed;
            this.pocket = pocket;
            this.durability = durability;
        }
    }

    public final Kind kind;

    public StillsuitItem(Kind kind, Holder<ArmorMaterial> material, Type type, Item.Properties properties) {
        super(material, type, properties.durability(type.getDurability(kind.durability)));
        this.kind = kind;
    }

    /** Share of the water a player loses that their suit catches, from 0 to 1. */
    public static double caught(Player player) {
        return caught(kindIn(player, EquipmentSlot.HEAD), kindIn(player, EquipmentSlot.CHEST), kindIn(player, EquipmentSlot.LEGS),
                kindIn(player, EquipmentSlot.FEET));
    }

    /** The same for any mix of pieces, where null is a missing one. */
    public static double caught(Kind helmet, Kind chest, Kind leggings, Kind boots) {
        if (helmet == null || chest == null) {
            return 0;
        }
        if (helmet == chest && chest == leggings && leggings == boots) {
            return chest.sealed;
        }
        return (helmet.core + chest.core) / 2 + (leggings == null ? 0 : leggings.leggings) + (boots == null ? 0 : boots.boots);
    }

    /** Whether all four pieces are the real thing, so that not even flying sand gets in. */
    public static boolean isSealedStillsuit(Player player) {
        return caught(player) == Kind.STILLSUIT.sealed;
    }

    private static Kind kindIn(Player player, EquipmentSlot slot) {
        return player.getItemBySlot(slot).getItem() instanceof StillsuitItem suit ? suit.kind : null;
    }

    /** Half drops in the pocket of a chest piece. */
    public static int pocket(ItemStack chest) {
        return chest.getOrDefault(ArrakisBlocks.POCKET, 0);
    }

    /** Puts half drops in the pocket of the suit a player wears. What doesn't fit is lost. */
    static void collect(Player player, int amount) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof StillsuitItem suit && pocket(chest) < suit.kind.pocket) {
            chest.set(ArrakisBlocks.POCKET, Math.min(suit.kind.pocket, pocket(chest) + amount));
        }
    }

    /** Drinks from the pocket through the tube, as much as there is room for. Returns how many half drops that was. */
    public static int sip(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        if (!data.active() || caught(player) == 0) {
            return 0;
        }
        int amount = Math.min(pocket(chest), ThirstData.FULL - data.water());
        if (amount > 0) {
            chest.set(ArrakisBlocks.POCKET, pocket(chest) - amount);
            data.add(amount);
            player.syncData(ArrakisAttachments.THIRST);
        }
        return amount;
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return Arrakis.id("textures/models/armor/" + kind.id + ".png");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (type == Type.CHESTPLATE) {
            var drops = new DecimalFormat("0.#");
            lines.add(Component.translatable("item.arrakis.stillsuit.pocket", drops.format(pocket(stack) / 2.0), drops.format(kind.pocket / 2.0))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(type == Type.HELMET || type == Type.CHESTPLATE ? "item.arrakis.stillsuit.core" : "item.arrakis.stillsuit.extra")
                .withStyle(ChatFormatting.GRAY));
    }
}
