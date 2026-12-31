package io.github.tdwolff.arrakis.nature;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dry scrub that grows on sand beside rocks. Gives fibre and sticks. */
public class ScrubBushBlock extends BushBlock {
    public static final MapCodec<ScrubBushBlock> CODEC = simpleCodec(ScrubBushBlock::new);

    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 13, 14);

    public ScrubBushBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<ScrubBushBlock> codec() {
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
