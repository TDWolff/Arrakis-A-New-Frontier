package io.github.tdwolff.arrakis.character;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Optional;

/** Asks players who they are, remembers it, and keeps their perks in force. */
public final class Characters {
    /** Dimensions that ask newcomers who they are. */
    public static final TagKey<DimensionType> ASKS = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("asks_for_character"));

    private static final ResourceLocation HEARTS = Arrakis.id("trooper_hearts");
    private static final ResourceLocation MINING = Arrakis.id("giedi_prime_mining");
    private static final ResourceLocation BLADE = Arrakis.id("swordmaster_blade");
    /** Health and damage are counted in half hearts. */
    private static final double EXTRA_HEALTH = 4;
    private static final double EXTRA_DAMAGE = 2;
    private static final double EXTRA_MINING = 0.2;
    /** A trooper's extra hunger: one more drumstick about every ten minutes. */
    private static final int HUNGER_TICKS = 80;
    private static final float HUNGER = 0.05F;

    private Characters() {}

    /** Who a player is, or null if they haven't said. */
    public static Character of(Player player) {
        return player.getData(ArrakisAttachments.CHARACTER).character().orElse(null);
    }

    public static boolean isAsking(Player player) {
        return player.getData(ArrakisAttachments.CHARACTER).asking();
    }

    private static void set(Player player, CharacterData data) {
        player.setData(ArrakisAttachments.CHARACTER, data);
        player.syncData(ArrakisAttachments.CHARACTER);
    }

    /** Settles who a player is. Their starting items come only the first time. */
    public static void choose(Player player, Character character) {
        CharacterData data = player.getData(ArrakisAttachments.CHARACTER);
        set(player, data.answer(character));
        applyPerks(player);
        if (!data.kitGiven()) {
            player.setHealth(player.getMaxHealth());
            for (ItemStack stack : character.kit()) {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
    }

    /** Forgets who a player is and takes back what that gave them, then asks again. Items and experience are not touched. */
    public static void reset(ServerPlayer player) {
        set(player, player.getData(ArrakisAttachments.CHARACTER).ask());
        applyPerks(player);
    }

    public static void setLook(Player player, Look look) {
        CharacterData data = player.getData(ArrakisAttachments.CHARACTER);
        data.character().ifPresent(character -> set(player,
                new CharacterData(Optional.of(character.withLook(look)), data.asking(), data.kitGiven(), data.collectors())));
    }

    /** Remembers a dew collector for the mental map. */
    public static void rememberCollector(Player player, BlockPos pos) {
        CharacterData data = player.getData(ArrakisAttachments.CHARACTER);
        player.setData(ArrakisAttachments.CHARACTER, data.withCollector(GlobalPos.of(player.level().dimension(), pos.immutable())));
    }

    static void forgetCollector(Player player, GlobalPos place) {
        player.setData(ArrakisAttachments.CHARACTER, player.getData(ArrakisAttachments.CHARACTER).withoutCollector(place));
    }

    /** Puts the lasting perks in force, and removes any that no longer belong. */
    private static void applyPerks(Player player) {
        Character character = of(player);
        change(player, Attributes.MAX_HEALTH, HEARTS, EXTRA_HEALTH, AttributeModifier.Operation.ADD_VALUE,
                character != null && character.background() == Background.TROOPER);
        change(player, Attributes.BLOCK_BREAK_SPEED, MINING, EXTRA_MINING, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                character != null && character.homeworld() == Homeworld.GIEDI_PRIME);
        holdBlade(player, character);
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
    }

    private static void holdBlade(Player player, Character character) {
        change(player, Attributes.ATTACK_DAMAGE, BLADE, EXTRA_DAMAGE, AttributeModifier.Operation.ADD_VALUE,
                character != null && character.background() == Background.SWORDMASTER && player.getMainHandItem().is(ItemTags.SWORDS));
    }

    private static void change(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation how, boolean wanted) {
        var instance = player.getAttribute(attribute);
        if (instance == null || wanted == instance.hasModifier(id)) {
            return;
        }
        if (wanted) {
            // Saved with the player, so that a trooper's extra hearts are still full after a reload.
            instance.addPermanentModifier(new AttributeModifier(id, amount, how));
        } else {
            instance.removeModifier(id);
        }
    }

    /** Asks anyone who has not said who they are, wherever that question is asked. */
    private static void greet(Player player) {
        CharacterData data = player.getData(ArrakisAttachments.CHARACTER);
        boolean asks = player.level().dimensionTypeRegistration().is(ASKS);
        if (data.character().isEmpty() && data.asking() != asks) {
            data = new CharacterData(data.character(), asks, data.kitGiven(), data.collectors());
        }
        set(player, data);
        applyPerks(player);
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        greet(event.getEntity());
    }

    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        greet(event.getEntity());
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        greet(event.getEntity());
        if (!event.isEndConquered()) {
            event.getEntity().setHealth(event.getEntity().getMaxHealth());
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        Character character = of(player);
        holdBlade(player, character);
        if (character != null && character.background() == Background.TROOPER && player.tickCount % HUNGER_TICKS == 0) {
            player.causeFoodExhaustion(HUNGER);
        }
    }

    /** Nothing hurts a player who is still deciding who they are. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && isAsking(player) && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            event.setCanceled(true);
        }
    }
}
