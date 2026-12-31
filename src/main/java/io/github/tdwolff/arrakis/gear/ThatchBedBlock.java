package io.github.tdwolff.arrakis.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bundles of desert fibre tied together. It works like any other bed, but is an ordinary block model. */
public final class ThatchBedBlock extends BedBlock {
    public static final MapCodec<BedBlock> CODEC = simpleCodec(ThatchBedBlock::new);

    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);

    public ThatchBedBlock(Properties properties) {
        // The colour only matters to the renderer of Minecraft's own beds.
        super(DyeColor.YELLOW, properties);
    }

    @Override
    public MapCodec<BedBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Minecraft's beds are drawn through theirs. This one needs none. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }
}
