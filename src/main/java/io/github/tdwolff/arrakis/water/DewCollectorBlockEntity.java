package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.worm.WormHearing;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Remembers how much dew has gathered. It goes by the time of day that has passed since it last looked, so nights that
 * were slept through, or spent far away, still count.
 */
public class DewCollectorBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4;
    /** Dew forms between these times of day. */
    public static final int DUSK = 13000;
    public static final int DAWN = 23000;

    private static final int DAY = 24000;
    private static final int TICKS_PER_DRINK = (DAWN - DUSK) / CAPACITY;
    private static final int CHECK_TICKS = 20;

    private int dew;
    private long checkedAt = -1;

    public DewCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(ArrakisBlocks.DEW_COLLECTOR_ENTITY.get(), pos, state);
    }

    static void tick(Level level, BlockPos pos, BlockState state, DewCollectorBlockEntity collector) {
        if (level.getGameTime() % CHECK_TICKS == 0) {
            collector.gather(level.getDayTime());
        }
    }

    /** Adds the dew that formed since the last look, up to a time of day. */
    public void gather(long now) {
        if (checkedAt >= 0 && now > checkedAt && canGather()) {
            dew = (int) Math.min(CAPACITY * TICKS_PER_DRINK, dew + nightTicks(checkedAt, now));
        }
        checkedAt = now;
        update();
    }

    /** Whether it stands on rock under open sky. */
    public boolean canGather() {
        // Looks for blocks overhead rather than sky light, which lags behind when a roof goes up.
        return level != null && level.getBlockState(worldPosition.below()).is(WormHearing.WORM_PROOF)
                && WormTerrain.height(level, worldPosition.getX(), worldPosition.getZ()) <= worldPosition.getY() + 1;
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
        if (level != null && getBlockState().getValue(DewCollectorBlock.DRINKS) != drinks()) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DewCollectorBlock.DRINKS, drinks()));
        }
    }

    /** How many ticks of night lie between two times. */
    public static long nightTicks(long from, long to) {
        return nightTicksBefore(to) - nightTicksBefore(from);
    }

    private static long nightTicksBefore(long time) {
        return Math.floorDiv(time, DAY) * (DAWN - DUSK) + Math.clamp(Math.floorMod(time, (long) DAY) - DUSK, 0, DAWN - DUSK);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Dew", dew);
        tag.putLong("CheckedAt", checkedAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dew = tag.getInt("Dew");
        checkedAt = tag.contains("CheckedAt") ? tag.getLong("CheckedAt") : -1;
    }
}
