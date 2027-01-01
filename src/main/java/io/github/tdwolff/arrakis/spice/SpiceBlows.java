package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;

/** Decides when and where spice blows. There is one at a time in a world, shared by everyone in it. */
public final class SpiceBlows extends SavedData {
    /** Dimensions with spice under the sand. */
    public static final TagKey<DimensionType> SPICY = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("spice_blows"));

    /** On by default. */
    public static GameRules.Key<GameRules.BooleanValue> rule;

    private static final Factory<SpiceBlows> FACTORY = new Factory<>(SpiceBlows::new, SpiceBlows::load);
    private static final String NAME = "arrakis_spice_blows";
    private static final int MINUTE = 60 * 20;
    /** When nobody is near the Deep Desert, look again this much later. */
    private static final int RETRY = 30 * 20;
    private static final int SMALLEST = 9;
    private static final int LARGEST = 14;

    private SpiceBlow blow;
    /** When the ground next starts to stir, or -1 if that is still to be decided. */
    private long next = -1;

    public static void registerRule() {
        rule = GameRules.register("arrakisSpiceBlows", GameRules.Category.UPDATES, GameRules.BooleanValue.create(true));
    }

    public static SpiceBlows of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimensionTypeRegistration().is(SPICY)) {
            of(level).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        boolean allowed = level.getGameRules().getBoolean(rule);
        if (blow != null && (!allowed || blow.isOver(now))) {
            stop(level);
        }
        if (blow == null && allowed && isDue(now, level.getRandom())) {
            List<ServerPlayer> players = level.getPlayers(player -> !player.isSpectator());
            var site = players.isEmpty() ? null : SpiceSites.find(level, players.get(level.getRandom().nextInt(players.size())).position());
            if (site == null) {
                next = now + RETRY;
                setDirty();
            } else {
                start(level, site.getX(), site.getZ(), SpiceBlow.BUILDS);
            }
        }
    }

    /** Whether the ground starts to stir now. */
    public boolean isDue(long time, RandomSource random) {
        // A time further off than any wait can be means that the clock was set back.
        if (next < 0 || next > time + ArrakisConfig.SPICE_BLOW_MINUTES.get() * MINUTE * 2) {
            plan(time, random);
        }
        return time >= next;
    }

    /** @param burst when the last one went off */
    private void plan(long burst, RandomSource random) {
        double minutes = ArrakisConfig.SPICE_BLOW_MINUTES.get() - 2 * random.nextDouble();
        next = burst + Math.max(0, (long) (minutes * MINUTE) - SpiceBlow.BUILDS);
        setDirty();
    }

    /** Lets one build up at a place. It replaces any that is under way. */
    public void start(ServerLevel level, int x, int z, int builds) {
        long now = level.getGameTime();
        blow = new SpiceBlow(now, now + builds, x, z, level.getRandom().nextIntBetweenInclusive(SMALLEST, LARGEST));
        plan(blow.burst(), level.getRandom());
    }

    /** Returns whether there was one to stop. */
    public boolean stop(ServerLevel level) {
        boolean any = blow != null;
        blow = null;
        setDirty();
        return any;
    }

    public static SpiceBlows load(CompoundTag tag, HolderLookup.Provider registries) {
        var blows = new SpiceBlows();
        blows.next = tag.contains("Next") ? tag.getLong("Next") : -1;
        if (tag.contains("Blow")) {
            CompoundTag saved = tag.getCompound("Blow");
            blows.blow = new SpiceBlow(saved.getLong("Start"), saved.getLong("Burst"), saved.getInt("X"), saved.getInt("Z"), saved.getInt("Radius"));
        }
        return blows;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("Next", next);
        if (blow != null) {
            var saved = new CompoundTag();
            saved.putLong("Start", blow.start());
            saved.putLong("Burst", blow.burst());
            saved.putInt("X", blow.x());
            saved.putInt("Z", blow.z());
            saved.putInt("Radius", blow.radius());
            tag.put("Blow", saved);
        }
        return tag;
    }
}
