package io.github.tdwolff.arrakis.worm;

import com.mojang.serialization.MapCodec;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A capsule spiked into the sand. Wound up, it pounds the ground and draws worms to itself. */
public class ThumperBlock extends BaseEntityBlock {
    public static final MapCodec<ThumperBlock> CODEC = simpleCodec(ThumperBlock::new);

    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 18, 13);

    public ThumperBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<ThumperBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The model is the bottom half. The top half moves, so it is drawn separately. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** The spike only holds in sand. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(WormHearing.CARRIES_VIBRATIONS);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThumperBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ArrakisBlocks.THUMPER_ENTITY.get(), ThumperBlockEntity::tick);
    }

    /** Twists the top to wind it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ThumperBlockEntity thumper) {
            if (thumper.wind()) {
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 0.6F + 0.1F * thumper.secondsLeft() / 15F);
                player.displayClientMessage(Component.translatable("arrakis.thumper.wound", thumper.secondsLeft()), true);
            } else {
                player.displayClientMessage(Component.translatable("arrakis.thumper.full"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
