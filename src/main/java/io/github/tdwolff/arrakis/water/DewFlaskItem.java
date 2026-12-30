package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/** Carries water, a few drinks at a time. */
public class DewFlaskItem extends Item {
    public static final int CAPACITY = 4;
    /** Half drops restored by one drink. */
    public static final int DRINK = 6;
    private static final int DRINK_TICKS = 32;

    public DewFlaskItem(Properties properties) {
        super(properties);
    }

    public static int drinks(ItemStack stack) {
        return stack.getOrDefault(ArrakisBlocks.DRINKS, 0);
    }

    public static ItemStack withDrinks(ItemStack stack, int drinks) {
        stack.set(ArrakisBlocks.DRINKS, drinks);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return drinks(stack) > 0 && Thirst.canDrink(player)
                ? ItemUtils.startUsingInstantly(level, player, hand)
                : InteractionResultHolder.pass(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player && drinks(stack) > 0) {
            if (!level.isClientSide) {
                withDrinks(stack, drinks(stack) - 1);
                Thirst.setWater(player, player.getData(ArrakisAttachments.THIRST).water() + DRINK);
                entity.gameEvent(GameEvent.DRINK);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.arrakis.dew_flask.drinks", drinks(stack), CAPACITY).withStyle(ChatFormatting.GRAY));
    }
}
