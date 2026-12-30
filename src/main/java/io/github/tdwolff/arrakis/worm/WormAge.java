package io.github.tdwolff.arrakis.worm;

import net.minecraft.util.ByIdMap;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

import java.util.function.IntFunction;

/** A worm's age decides its size. The older the worm, the rarer it is. */
public enum WormAge implements StringRepresentable {
    JUVENILE("juvenile", 7, 0.44, 0.66, 6, 110, 20, true),
    ADULT("adult", 14, 0.42, 0.64, 3, 200, 35, true),
    /** Rare, and only in the deep desert. It always charges. */
    GRANDFATHER("grandfather", 50, 0.40, 0.80, 0.8, 400, 50, false);

    public static final IntFunction<WormAge> BY_ID =
            ByIdMap.continuous(WormAge::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

    /** Adults become more common with distance, from the world spawn to the edge of the deep desert. */
    private static final float ADULT_CHANCE_AT_SPAWN = 0.15F;
    private static final float ADULT_CHANCE_IN_DEEP_DESERT = 0.45F;
    private static final float GRANDFATHER_CHANCE = 0.05F;

    /** The same chances for a worm called by a thumper on wide open sand. */
    private static final float THUMPER_ADULT_CHANCE_AT_SPAWN = 0.45F;
    private static final float THUMPER_ADULT_CHANCE_IN_DEEP_DESERT = 0.75F;
    private static final float THUMPER_GRANDFATHER_CHANCE = 0.2F;

    private final String name;
    /** Blocks across. */
    public final int width;
    /** Blocks per tick. A sprinting player manages 0.28. */
    public final double speed;
    /** Blocks per tick while charging with its mouth open. */
    public final double chargeSpeed;
    /** Sharpest turn, in degrees per tick. */
    public final double turn;
    /** Ticks for the whole body to follow the head underground. */
    public final int diveTicks;
    /** To come up from below, the worm goes under this many blocks away from its prey and tunnels the rest. */
    public final int tunnel;
    /** Whether it ever attacks from below. */
    public final boolean comesFromBelow;

    WormAge(String name, int width, double speed, double chargeSpeed, double turn, int diveTicks, int tunnel, boolean comesFromBelow) {
        this.name = name;
        this.width = width;
        this.speed = speed;
        this.chargeSpeed = chargeSpeed;
        this.turn = turn;
        this.diveTicks = diveTicks;
        this.tunnel = tunnel;
        this.comesFromBelow = comesFromBelow;
    }

    /**
     * @param remoteness 0 at the world spawn, 1 where adults are as common as they get
     * @param lure       0 for footsteps, up to 1 for a thumper far from any rock
     */
    public static WormAge pick(RandomSource random, float remoteness, boolean grandfatherAllowed, float lure) {
        if (grandfatherAllowed && random.nextFloat() < Mth.lerp(lure, GRANDFATHER_CHANCE, THUMPER_GRANDFATHER_CHANCE)) {
            return GRANDFATHER;
        }
        float footsteps = Mth.lerp(remoteness, ADULT_CHANCE_AT_SPAWN, ADULT_CHANCE_IN_DEEP_DESERT);
        float thumper = Mth.lerp(remoteness, THUMPER_ADULT_CHANCE_AT_SPAWN, THUMPER_ADULT_CHANCE_IN_DEEP_DESERT);
        return random.nextFloat() < Mth.lerp(lure, footsteps, thumper) ? ADULT : JUVENILE;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
