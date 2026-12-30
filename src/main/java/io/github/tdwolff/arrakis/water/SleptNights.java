package io.github.tdwolff.arrakis.water;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/** Adds up the hours of night that players slept through, so that dew still forms while they are in bed. */
public final class SleptNights extends SavedData {
    private static final Factory<SleptNights> FACTORY = new Factory<>(SleptNights::new, SleptNights::load);

    private long ticks;

    public static SleptNights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "arrakis_slept_nights");
    }

    public long ticks() {
        return ticks;
    }

    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            of(level).add(DewCollectorBlockEntity.nightTicks(level.getDayTime(), event.getNewTime()));
        }
    }

    private void add(long slept) {
        ticks += Math.max(0, slept);
        setDirty();
    }

    private static SleptNights load(CompoundTag tag, HolderLookup.Provider registries) {
        var nights = new SleptNights();
        nights.ticks = tag.getLong("Ticks");
        return nights;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("Ticks", ticks);
        return tag;
    }
}
