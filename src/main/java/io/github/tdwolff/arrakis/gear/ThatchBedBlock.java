package io.github.tdwolff.arrakis.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A thin mat of desert fibre bundles tied together. It works like any other bed, but is an ordinary block model. */
public final class ThatchBedBlock extends BedBlock {
    public static final MapCodec<BedBlock> CODEC = simpleCodec(ThatchBedBlock::new);

    /** In pixels. Barely more than a mat. */
    public static final int HEIGHT = 3;

    private static final VoxelShape SHAPE = box(0, 0, 0, 16, HEIGHT, 16);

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

    /** Too thin to break a fall. */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        entity.causeFallDamage(distance, 1, level.damageSources().fall());
    }

    /** And nobody bounces on it. */
    @Override
    public void updateEntityAfterFallOn(BlockGetter level, Entity entity) {
        entity.setDeltaMovement(entity.getDeltaMovement().multiply(1, 0, 1));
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
