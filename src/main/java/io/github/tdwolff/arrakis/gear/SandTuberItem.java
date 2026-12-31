package io.github.tdwolff.arrakis.gear;

import io.github.tdwolff.arrakis.water.Thirst;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Raw, it holds a little water. Roasting drives that out. */
public final class SandTuberItem extends Item {
    /** In half drops. */
    public static final int WATER = 1;

    public SandTuberItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof Player player) {
            Thirst.moisten(player, WATER);
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
