package io.github.tdwolff.arrakis.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.SplittableRandom;

/**
 * Scatters {@link RockFormation}s, at most one to each square of a grid. Above zero inside the rock. It is worked out for
 * every single block, so the shapes are sharp and can overhang.
 */
public final class RockFormations implements DensityFunction {
    public static final KeyDispatchDataCodec<RockFormations> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("where").forGetter(function -> function.where),
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("scatter").forGetter(function -> function.scatter),
                    Codec.intRange(2 * RockFormation.REACH + 1, 4096).fieldOf("spacing").forGetter(function -> function.spacing),
                    Codec.doubleRange(0, 1).fieldOf("chance").forGetter(function -> function.chance)
            ).apply(instance, RockFormations::new)));

    /** Height of the flat sand. */
    private static final int GROUND = 64;
    private static final double OUTSIDE = -1;
    private static final double MOST = 64;

    /** @param formation null if the square is empty */
    private record Square(int column, int row, int x, int z, RockFormation formation) {}

    private final DensityFunction where;
    private final DensityFunction scatter;
    private final int spacing;
    private final double chance;
    /** The square asked about last. Neighbouring blocks nearly always share it. Safe to race on, as squares never change. */
    private Square last;

    /**
     * @param where   formations stand only where this is above zero
     * @param scatter a noise used as the source of chance, so that every world has its own
     * @param spacing width of a grid square in blocks
     * @param chance  how many squares have one
     */
    public RockFormations(DensityFunction where, DensityFunction scatter, int spacing, double chance) {
        this.where = where;
        this.scatter = scatter;
        this.spacing = spacing;
        this.chance = chance;
    }

    @Override
    public double compute(FunctionContext context) {
        int y = context.blockY() - GROUND;
        if (y > RockFormation.TOP || y < RockFormation.BOTTOM) {
            return OUTSIDE;
        }
        Square square = squareAt(Math.floorDiv(context.blockX(), spacing), Math.floorDiv(context.blockZ(), spacing));
        if (square.formation == null) {
            return OUTSIDE;
        }
        return Mth.clamp(square.formation.inside(context.blockX() - square.x, y, context.blockZ() - square.z), OUTSIDE, MOST);
    }

    private Square squareAt(int column, int row) {
        Square square = last;
        if (square == null || square.column != column || square.row != row) {
            square = lay(column, row);
            last = square;
        }
        return square;
    }

    private Square lay(int column, int row) {
        // Far enough apart that neighbouring squares have nothing in common.
        double noise = scatter.compute(new SinglePointContext(column * 1009, 0, row * 1013));
        var random = new SplittableRandom(Double.doubleToLongBits(noise));
        // Each formation fits wholly inside its own square.
        int room = spacing - 2 * RockFormation.REACH;
        int x = column * spacing + RockFormation.REACH + random.nextInt(room);
        int z = row * spacing + RockFormation.REACH + random.nextInt(room);
        boolean stands = random.nextDouble() < chance && where.compute(new SinglePointContext(x, 0, z)) > 0;
        return new Square(column, row, x, z, stands ? new RockFormation(random.nextLong()) : null);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new RockFormations(where.mapAll(visitor), scatter.mapAll(visitor), spacing, chance));
    }

    @Override
    public double minValue() {
        return OUTSIDE;
    }

    @Override
    public double maxValue() {
        return MOST;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
