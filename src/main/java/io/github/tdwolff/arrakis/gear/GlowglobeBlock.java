package io.github.tdwolff.arrakis.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A lamp that floats wherever it is put. It drifts a little, so it is drawn separately. */
public final class GlowglobeBlock extends BaseEntityBlock {
    public static final MapCodec<GlowglobeBlock> CODEC = simpleCodec(GlowglobeBlock::new);

    private static final VoxelShape SHAPE = box(3, 3, 3, 13, 13, 13);

    public GlowglobeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<GlowglobeBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** It gives way when walked into. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GlowglobeBlockEntity(pos, state);
    }
}
