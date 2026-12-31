package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.farm.DampCropBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlock;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/** Carries water, a few drinks at a time. */
public class WaterJugItem extends Item {
    public static final int CAPACITY = 4;
    /** Half drops restored by one drink. */
    public static final int DRINK = 6;
    private static final int DRINK_TICKS = 32;

    public WaterJugItem(Properties properties) {
        super(properties);
    }

    public static int drinks(ItemStack stack) {
        return stack.getOrDefault(ArrakisBlocks.DRINKS, 0);
    }

    public static ItemStack withDrinks(ItemStack stack, int drinks) {
        stack.set(ArrakisBlocks.DRINKS, drinks);
        return stack;
    }

    /** Pours a drink on dune sand to grow something in. Only while sneaking, so that nobody wastes one when they meant to drink. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockState(pos).getBlock() instanceof DampCropBlock) {
            pos = pos.below();
        }
        ItemStack stack = context.getItemInHand();
        if (player == null || !player.isSecondaryUseActive() || !player.mayBuild() || drinks(stack) == 0 || !DampSandBlock.isThirsty(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            DampSandBlock.water(level, pos);
            withDrinks(stack, drinks(stack) - 1);
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.3, 0, 0.3, 0);
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1, 0.9F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
                Thirst.drink(player, DRINK);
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
        lines.add(Component.translatable("item.arrakis.water_jug.drinks", drinks(stack), CAPACITY).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.arrakis.water_jug.pour").withStyle(ChatFormatting.DARK_GRAY));
    }
}
