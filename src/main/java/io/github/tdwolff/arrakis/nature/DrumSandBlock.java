package io.github.tdwolff.arrakis.nature;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** Sand packed so tightly that it booms underfoot. */
public final class DrumSandBlock extends ColoredFallingBlock {
    public DrumSandBlock(ColorRGBA dust, Properties properties) {
        super(dust, properties);
    }

    /** Only every second step booms, or the booms would run into each other at a sprint. The others just crunch. */
    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        // A step is taken each time this grows by one.
        return entity != null && (int) entity.moveDist % 2 != 0 ? SoundType.SAND : super.getSoundType(state, level, pos, entity);
    }
}
