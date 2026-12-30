package io.github.tdwolff.arrakis.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Blocks from the middle of the world, whatever the height. */
public record OriginDistance() implements DensityFunction.SimpleFunction {
    public static final KeyDispatchDataCodec<OriginDistance> CODEC = KeyDispatchDataCodec.of(MapCodec.unit(new OriginDistance()));

    @Override
    public double compute(FunctionContext context) {
        return Math.hypot(context.blockX(), context.blockZ());
    }

    @Override
    public double minValue() {
        return 0;
    }

    /** The corner of the largest possible world. */
    @Override
    public double maxValue() {
        return 30_000_000 * Math.sqrt(2);
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
