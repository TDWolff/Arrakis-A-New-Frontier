package io.github.tdwolff.arrakis.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A ring of leaves on the sand beside rocks, over a root worth digging up. */
public final class SandTuberBlock extends BushBlock {
    public static final MapCodec<SandTuberBlock> CODEC = simpleCodec(SandTuberBlock::new);

    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 7, 15);

    public SandTuberBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SandTuberBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.is(BlockTags.SAND);
    }
}
