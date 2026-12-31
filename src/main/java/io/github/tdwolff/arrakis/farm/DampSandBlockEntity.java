package io.github.tdwolff.arrakis.farm;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.SleptNights;
import io.github.tdwolff.arrakis.water.Thirst;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Remembers how wet the sand is and how far its plant has grown. Like a dew collector it counts time that really passes,
 * including while players sleep or are far away, and works out afterwards when the sun was on it.
 */
public final class DampSandBlockEntity extends BlockEntity {
    /** How many ticks under a high sun dry it out. */
    public static final int SOAKED = 4800;
    /** A plant ripens in two whole nights. */
    public static final int RIPE = 2 * (DewCollectorBlockEntity.DAWN - DewCollectorBlockEntity.DUSK);
    /** How much faster a storm dries it than the sun. Enough for one storm to dry it all the way. */
    private static final double STORM_DRIES = 1.8;
    /** Growth at which a plant starts to look bigger. */
    private static final int TUFT = 5000;
    private static final int RING = 12000;
    /** Plants grow mostly in the cool of the night. */
    private static final double DAY_GROWTH = 0.2;

    private static final int CHECK_TICKS = 20;
    /** Time away is gone through in steps this long, since the sun moves. */
    private static final int STEP = 1000;
    /** By then everything has either ripened or dried. */
    private static final int LONGEST = 4 * 24000;

    private double water = SOAKED;
    private double growth;
    /** Whether there was something to harvest when it last looked. */
    private boolean bearing;
    private long checkedAt = -1;
    private long sleptBefore;

    public DampSandBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlocks.DAMP_SAND_ENTITY.get(), pos, state);
    }

    static void tick(Level level, BlockPos pos, BlockState state, DampSandBlockEntity sand) {
        // Plots take turns, so that a big farm doesn't look for the sun all at once.
        if (Math.floorMod(level.getGameTime() + pos.asLong(), CHECK_TICKS) == 0) {
            sand.pass(level.getGameTime(), level.getDayTime(), SleptNights.of((ServerLevel) level).ticks());
        }
    }

    /** Lets the time since the last look go by. The arguments are those of {@link DewCollectorBlockEntity#gather}. */
    public void pass(long now, long dayTime, long slept) {
        checkPlant();
        if (isRemoved()) {
            return;
        }
        if (checkedAt >= 0 && now >= checkedAt) {
            boolean fed = isBesideCollector();
            for (long left = Math.min(now - checkedAt, LONGEST); left > 0; left -= STEP) {
                long step = Math.min(STEP, left);
                long from = dayTime - left;
                long night = DewCollectorBlockEntity.nightTicks(from, from + step);
                if (fed && night > 0) {
                    water = SOAKED;
                }
                grow(night + (step - night) * DAY_GROWTH);
                if (!getBlockState().getValue(DampSandBlock.COVERED) && water > 0) {
                    float sun = level.dimensionType().timeOfDay(from + step / 2);
                    Vec3 surface = Vec3.atCenterOf(worldPosition).add(0, 0.6, 0);
                    // Whoever comes back later finds out about the sun they missed, but not about storms.
                    boolean blown = left <= CHECK_TICKS && Sandstorms.isFierce(level, surface.x, surface.z);
                    water = Math.max(0, water - step * (!blown ? Thirst.sunlight(level, surface, sun)
                            : Sandstorms.isSheltered(level, Sandstorms.in(level), surface) ? 0 : STORM_DRIES));
                }
            }
            if (slept > sleptBefore) {
                if (fed) {
                    water = SOAKED;
                }
                grow(slept - sleptBefore);
            }
        }
        checkedAt = now;
        sleptBefore = slept;
        update();
    }

    void soak() {
        if (water < SOAKED) {
            water = SOAKED;
            update();
        }
    }

    public double water() {
        return water;
    }

    private void grow(double amount) {
        BlockPos above = worldPosition.above();
        BlockState plant = level.getBlockState(above);
        if (water <= 0 || !(plant.getBlock() instanceof DampCropBlock crop) || crop.isRipe(plant)) {
            return;
        }
        growth += amount;
        int age = growth >= RIPE ? DampCropBlock.RIPE : growth >= RING ? 2 : growth >= TUFT ? 1 : 0;
        if (age != plant.getValue(DampCropBlock.AGE)) {
            level.setBlockAndUpdate(above, crop.atAge(age));
        }
    }

    /** Uses up the water and the thatch once a harvest is taken, and forgets a plant that was pulled out early. */
    void checkPlant() {
        BlockState plant = level.getBlockState(worldPosition.above());
        boolean isCrop = plant.getBlock() instanceof DampCropBlock;
        boolean ready = plant.getBlock() instanceof DampCropBlock crop ? crop.isRipe(plant)
                : plant.is(ArrakisBlocks.SCRUB_BUSH) || plant.is(ArrakisGear.SAND_TUBER_PLANT);
        if (!isCrop) {
            growth = 0;
        }
        if (ready == bearing) {
            return;
        }
        bearing = ready;
        if (!ready) {
            growth = 0;
            water = 0;
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DampSandBlock.COVERED, false));
        }
        update();
    }

    /** Whether a working dew collector stands next to it, on the same level or one up. */
    private boolean isBesideCollector() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int up = 0; up <= 1; up++) {
                BlockPos pos = worldPosition.relative(side).above(up);
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof DewCollectorBlockEntity collector && collector.canGather()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void update() {
        setChanged();
        if (water <= 0 && !(level.getBlockState(worldPosition.above()).getBlock() instanceof DampCropBlock)) {
            level.setBlockAndUpdate(worldPosition, ArrakisBlocks.DUNE_SAND.get().defaultBlockState());
            return;
        }
        int wetness = water <= 0 ? DampSandBlock.DRY : water < SOAKED / 2.0 ? DampSandBlock.DRYING : DampSandBlock.WET;
        if (getBlockState().getValue(DampSandBlock.WETNESS) != wetness) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DampSandBlock.WETNESS, wetness));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("Water", water);
        tag.putDouble("Growth", growth);
        tag.putBoolean("Bearing", bearing);
        tag.putLong("CheckedAge", checkedAt);
        tag.putLong("SleptBefore", sleptBefore);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water = tag.contains("Water") ? tag.getDouble("Water") : SOAKED;
        growth = tag.getDouble("Growth");
        bearing = tag.getBoolean("Bearing");
        checkedAt = tag.contains("CheckedAge") ? tag.getLong("CheckedAge") : -1;
        sleptBefore = tag.getLong("SleptBefore");
    }
}
