package io.github.tdwolff.arrakis.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * A surface rule condition that holds for the blocks of rock formations, so they stay rock where everything else is sand.
 * It reads the formations from the router's vein_gap, which nothing else uses while ore veins are off.
 */
public record InFormation() implements SurfaceRules.ConditionSource {
    public static final KeyDispatchDataCodec<InFormation> CODEC = KeyDispatchDataCodec.of(MapCodec.unit(new InFormation()));

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context context) {
        DensityFunction formations = context.randomState.router().veinGap();
        return () -> formations.compute(new DensityFunction.SinglePointContext(context.blockX, context.blockY, context.blockZ)) > 0;
    }

    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() {
        return CODEC;
    }
}
