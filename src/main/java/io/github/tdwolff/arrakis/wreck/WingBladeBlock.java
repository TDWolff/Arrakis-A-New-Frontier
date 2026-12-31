package io.github.tdwolff.arrakis.wreck;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A quarter of a block thick. It lies at one of four heights, so that a drooping wing slopes, or stands on edge and leans the same way. */
public final class WingBladeBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<WingBladeBlock> CODEC = simpleCodec(WingBladeBlock::new);
    /** How far up it lies, or how far over it stands, in quarters of a block. */
    public static final IntegerProperty STEP = IntegerProperty.create("step", 0, 3);
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");

    private static final int THICK = 4;

    public WingBladeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STEP, 0).setValue(UPRIGHT, false));
    }

    @Override
    protected MapCodec<WingBladeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEP, UPRIGHT);
    }

    /** Against a wall it stands on edge. Otherwise it lies as high as the place that was clicked. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean upright = context.getClickedFace().getAxis().isHorizontal() && context.isSecondaryUseActive();
        double height = context.getClickLocation().y - context.getClickedPos().getY();
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection()).setValue(UPRIGHT, upright)
                .setValue(STEP, upright ? 0 : Mth.clamp((int) (height * 4), 0, 3));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int from = state.getValue(STEP) * THICK;
        int to = from + THICK;
        if (!state.getValue(UPRIGHT)) {
            return box(0, from, 0, 16, to, 16);
        }
        return switch (state.getValue(FACING)) {
            case EAST -> box(0, 0, from, 16, 16, to);
            case SOUTH -> box(16 - to, 0, 0, 16 - from, 16, 16);
            case WEST -> box(0, 0, 16 - to, 16, 16, 16 - from);
            default -> box(from, 0, 0, to, 16, 16);
        };
    }
}
