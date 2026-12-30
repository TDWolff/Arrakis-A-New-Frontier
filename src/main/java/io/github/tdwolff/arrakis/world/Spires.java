package io.github.tdwolff.arrakis.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Lone towers of rock, at most one to each square of a grid. The result is the height in blocks. Each has a low skirt that
 * can be walked up from the sand, a shelf to stand on, and tiers rising to a narrow top.
 *
 * @param where   spires stand only where this is above zero
 * @param scatter a noise used as the source of chance, so that every world has its own
 * @param spacing width of a grid square in blocks
 * @param chance  how many squares have one
 */
public record Spires(DensityFunction where, DensityFunction scatter, int spacing, double chance) implements DensityFunction {
    public static final KeyDispatchDataCodec<Spires> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("where").forGetter(Spires::where),
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("scatter").forGetter(Spires::scatter),
                    Codec.intRange(96, 4096).fieldOf("spacing").forGetter(Spires::spacing),
                    Codec.doubleRange(0, 1).fieldOf("chance").forGetter(Spires::chance)
            ).apply(instance, Spires::new)));

    /** Keeps each spire wholly inside its own square. */
    private static final int MARGIN = 36;
    private static final double SKIRT = 9;
    private static final double SHELF = 3;
    private static final double MIN_RADIUS = 11;
    private static final double MAX_RADIUS = 18;
    private static final double MIN_HEIGHT = 28;
    private static final double MAX_HEIGHT = 52;

    @Override
    public double compute(FunctionContext context) {
        int column = Math.floorDiv(context.blockX(), spacing);
        int row = Math.floorDiv(context.blockZ(), spacing);
        int room = spacing - 2 * MARGIN;
        int x = column * spacing + MARGIN + (int) (chance(column, row, 0) * room);
        int z = row * spacing + MARGIN + (int) (chance(column, row, 1) * room);
        double dx = context.blockX() - x;
        double dz = context.blockZ() - z;
        double distance = Math.hypot(dx, dz);
        if (distance > MARGIN || chance(column, row, 2) >= chance || where.compute(new SinglePointContext(x, 0, z)) <= 0) {
            return 0;
        }
        double angle = Math.atan2(dz, dx);
        double lean = chance(column, row, 3) * Math.PI * 2;
        double radius = Mth.lerp(chance(column, row, 4), MIN_RADIUS, MAX_RADIUS)
                * (1 + 0.13 * Math.sin(2 * angle + lean) + 0.08 * Math.sin(3 * angle - lean * 2));
        double height = Mth.lerp(chance(column, row, 5), MIN_HEIGHT, MAX_HEIGHT);
        if (distance > radius) {
            return Math.max(0, SHELF * (1 - (distance - radius) / SKIRT));
        }
        double in = 1 - distance / radius;
        return SHELF + rise(in, 0.25, 0.35, height * 0.35) + rise(in, 0.45, 0.55, height * 0.35) + rise(in, 0.65, 0.8, height * 0.3 - SHELF);
    }

    private static double rise(double in, double from, double to, double height) {
        return height * Mth.clamp((in - from) / (to - from), 0, 1);
    }

    /** A number from 0 to 1 that is always the same for one square of one world. */
    private double chance(int column, int row, int which) {
        // Far enough apart that neighbouring squares have nothing in common.
        double noise = scatter.compute(new SinglePointContext(column * 1009 + which * 337, 0, row * 1013 - which * 419));
        return Mth.frac(noise * 4096);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Spires(where.mapAll(visitor), scatter.mapAll(visitor), spacing, chance));
    }

    @Override
    public double minValue() {
        return 0;
    }

    @Override
    public double maxValue() {
        return MAX_HEIGHT;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
