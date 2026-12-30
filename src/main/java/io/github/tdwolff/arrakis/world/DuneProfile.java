package io.github.tdwolff.arrakis.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Rows of wind-shaped dunes: a long, gentle windward slope up to a crest, then a short, steep slip face.
 *
 * @param warp      bends the rows, measured in wavelengths
 * @param amplitude crest height; also the unit of the result
 */
public record DuneProfile(DensityFunction warp, DensityFunction amplitude, double wavelength) implements DensityFunction {
    public static final KeyDispatchDataCodec<DuneProfile> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("warp").forGetter(DuneProfile::warp),
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("amplitude").forGetter(DuneProfile::amplitude),
                    Codec.doubleRange(8, 4096).fieldOf("wavelength").forGetter(DuneProfile::wavelength)
            ).apply(instance, DuneProfile::new)));

    private static final double WIND_X = 0.94;
    private static final double WIND_Z = 0.34;
    /** Fraction of each wavelength taken up by the windward slope. */
    private static final double CREST = 0.72;

    @Override
    public double compute(FunctionContext context) {
        double height = amplitude.compute(context);
        if (height <= 0) {
            return 0;
        }
        double phase = Mth.frac((context.blockX() * WIND_X + context.blockZ() * WIND_Z) / wavelength + warp.compute(context));
        double slope = phase < CREST ? phase / CREST : (1 - phase) / (1 - CREST);
        // Flatten the trough but keep the crest sharp.
        return height * slope * (0.4 + 0.6 * slope);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new DuneProfile(warp.mapAll(visitor), amplitude.mapAll(visitor), wavelength));
    }

    @Override
    public double minValue() {
        return 0;
    }

    @Override
    public double maxValue() {
        return Math.max(0, amplitude.maxValue());
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
