package io.github.tdwolff.arrakis.tent;

import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

/** A folded stilltent. It is pitched with its door towards whoever puts it up. */
public final class StilltentItem extends Item {
    public StilltentItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        BlockPos ground = context.getClickedPos();
        double top = level.getBlockState(ground).getCollisionShape(level, ground).max(Direction.Axis.Y);
        // In the middle of a block, since that is where sleepers lie.
        var tent = new Stilltent(ArrakisEntities.STILLTENT.get(), level);
        tent.moveTo(ground.getX() + 0.5, ground.getY() + Math.max(0, top), ground.getZ() + 0.5, context.getRotation() + 180, 0);
        if (!level.noCollision(tent, tent.getBoundingBox().deflate(0.01))) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable("arrakis.stilltent.no_room"), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.addFreshEntity(tent);
            level.playSound(null, tent.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, 0.8F);
            level.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, tent.position());
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
