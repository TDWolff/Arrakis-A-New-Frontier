package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.farm.DampSandBlock;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.worm.WormHearing;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Remembers how much dew has gathered. Dew forms bit by bit for as long as the collector stands out at night, so one put
 * up halfway through the night gives half as much. Only time that really passes counts, including while players sleep or
 * are far away. Changing the clock does not.
 */
public class DewCollectorBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4;
    /** Dew forms between these times of day. */
    public static final int DUSK = 13000;
    public static final int DAWN = 23000;

    /** Steps in which the water visibly rises. */
    public static final int LEVELS = 16;

    private static final int DAY = 24000;
    private static final int FULL = DAWN - DUSK;
    private static final int TICKS_PER_DRINK = FULL / CAPACITY;
    private static final int CHECK_TICKS = 20;

    private static final double WELL_PLACED = 1.25;

    private int dew;
    /** Whether a Planetologist put it up. */
    private boolean wellPlaced;
    /** World age and hours slept when it last looked, or -1 if it has only just been put up. */
    private long checkedAt = -1;
    private long sleptBefore;

    public DewCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(ArrakisBlocks.DEW_COLLECTOR_ENTITY.get(), pos, state);
    }

    static void tick(Level level, BlockPos pos, BlockState state, DewCollectorBlockEntity collector) {
        if (level.getGameTime() % CHECK_TICKS == 0) {
            collector.gather(level.getGameTime(), level.getDayTime(), SleptNights.of((ServerLevel) level).ticks());
        }
    }

    /**
     * Adds the dew that formed since the last look.
     *
     * @param now     the age of the world, which only ever moves forward with time that really passes
     * @param dayTime the time of day it is now
     * @param slept   night ticks that players have slept through so far
     */
    public void gather(long now, long dayTime, long slept) {
        if (checkedAt >= 0 && now >= checkedAt && canGather()) {
            long passed = now - checkedAt;
            long night = nightTicks(dayTime - passed, dayTime) + Math.max(0, slept - sleptBefore);
            dew = (int) Math.min(FULL, dew + Math.round(night * (wellPlaced ? WELL_PLACED : 1)));
            if (night > 0) {
                waterSand();
            }
        }
        checkedAt = now;
        sleptBefore = slept;
        update();
    }

    /** Whatever drips off the sail keeps the sand on all four sides damp, level with the basin or with the rock under it. */
    private void waterSand() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = worldPosition.relative(side);
            if (level.hasChunkAt(beside)) {
                DampSandBlock.water(level, beside);
                DampSandBlock.water(level, beside.below());
            }
        }
    }

    void setWellPlaced(boolean wellPlaced) {
        this.wellPlaced = wellPlaced;
        setChanged();
    }

    /** Whether it stands on rock under open sky, out of any storm. */
    public boolean canGather() {
        // Looks for blocks overhead rather than sky light, which lags behind when a roof goes up.
        return level != null && level.getBlockState(worldPosition.below()).is(WormHearing.WORM_PROOF)
                && WormTerrain.height(level, worldPosition.getX(), worldPosition.getZ()) <= worldPosition.getY() + 1
                && !Sandstorms.isFierce(level, worldPosition.getX() + 0.5, worldPosition.getZ() + 0.5);
    }

    public int drinks() {
        return dew / TICKS_PER_DRINK;
    }

    /** Takes out up to a number of drinks. Returns how many there were. */
    public int take(int wanted) {
        int taken = Math.min(wanted, drinks());
        dew -= taken * TICKS_PER_DRINK;
        update();
        return taken;
    }

    private void update() {
        setChanged();
        int water = dew * LEVELS / FULL;
        if (level != null && getBlockState().getValue(DewCollectorBlock.WATER) != water) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DewCollectorBlock.WATER, water));
        }
    }

    /** How many ticks of night lie between two times. */
    public static long nightTicks(long from, long to) {
        return nightTicksBefore(to) - nightTicksBefore(from);
    }

    private static long nightTicksBefore(long time) {
        return Math.floorDiv(time, DAY) * FULL + Math.clamp(Math.floorMod(time, (long) DAY) - DUSK, 0, FULL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Dew", dew);
        tag.putBoolean("WellPlaced", wellPlaced);
        tag.putLong("CheckedAge", checkedAt);
        tag.putLong("SleptBefore", sleptBefore);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dew = tag.getInt("Dew");
        wellPlaced = tag.getBoolean("WellPlaced");
        checkedAt = tag.contains("CheckedAge") ? tag.getLong("CheckedAge") : -1;
        sleptBefore = tag.getLong("SleptBefore");
    }
}
