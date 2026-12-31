package io.github.tdwolff.arrakis.gear;

import io.github.tdwolff.arrakis.registry.ArrakisGear;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing. It is only there so that the globe can be drawn drifting. */
public final class GlowglobeBlockEntity extends BlockEntity {
    public GlowglobeBlockEntity(BlockPos pos, BlockState state) {
        super(ArrakisGear.GLOWGLOBE_ENTITY.get(), pos, state);
    }
}
