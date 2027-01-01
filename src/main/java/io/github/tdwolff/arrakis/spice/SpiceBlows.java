package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Decides when and where spice blows. There is one at a time in a world, shared by everyone in it. */
public final class SpiceBlows extends SavedData {
    /** Dimensions with spice under the sand. */
    public static final TagKey<DimensionType> SPICY = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("spice_blows"));

    /** On by default. */
    public static GameRules.Key<GameRules.BooleanValue> rule;

    private static final Factory<SpiceBlows> FACTORY = new Factory<>(SpiceBlows::new, SpiceBlows::load);
    private static final String NAME = "arrakis_spice_blows";
    private static final int MINUTE = 60 * 20;
    /** When there is no open sand near anyone, look again this much later. */
    private static final int RETRY = 30 * 20;
    private static final int LOADS_BEFORE = 30 * 20;
    private static final int LOADED_FOR = 100;
    private static final TicketType<ChunkPos> LOADS = TicketType.create("arrakis_spice_blow", Comparator.comparingLong(ChunkPos::toLong), LOADED_FOR);

    /** The blow in this player's own world. Servers never use it. */
    private static SpiceBlow seen;

    private SpiceBlow blow;
    /** Whether its spice already lies on the sand. */
    private boolean laid;
    /** When the ground next starts to stir, or -1 if that is still to be decided. */
    private long next = -1;

    public static void registerRule() {
        rule = GameRules.register("arrakisSpiceBlows", GameRules.Category.UPDATES, GameRules.BooleanValue.create(true));
    }

    public static SpiceBlows of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The one building up or going off in a world, or null. */
    public static SpiceBlow in(Level level) {
        if (!level.dimensionTypeRegistration().is(SPICY)) {
            return null;
        }
        return level instanceof ServerLevel server ? of(server).blow : seen;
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
        if (blow != null && !laid) {
            prepare(level, now);
        }
        if (blow == null && allowed && isDue(now, level.getRandom())) {
            List<ServerPlayer> players = level.getPlayers(player -> !player.isSpectator());
            var site = players.isEmpty() ? null : SpiceSites.find(level, players.get(level.getRandom().nextInt(players.size())).position());
            if (site == null) {
                next = now + RETRY;
                setDirty();
            } else {
                start(level, site.x(), site.z(), site.size(), SpiceBlow.BUILDS);
            }
        }
    }

    /** Loads the land under a blow shortly before it goes off, wherever the players are, and lays the spice once it has. */
    private void prepare(ServerLevel level, long now) {
        if (blow.burst() - now > LOADS_BEFORE) {
            return;
        }
        var middle = new ChunkPos(new BlockPos(blow.x(), 0, blow.z()));
        if (now % LOADED_FOR == 0) {
            level.getChunkSource().addRegionTicket(LOADS, middle, 3, middle);
        }
        if (blow.hasBurst(now) && level.hasChunksAt(blow.x() - blow.radius(), 0, blow.z() - blow.radius(), blow.x() + blow.radius(), 0, blow.z() + blow.radius())) {
            laid = true;
            SpiceFields.of(level).lay(level, blow);
            BlowHarm.strike(level, blow);
            setDirty();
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
    public void start(ServerLevel level, int x, int z, SpiceSize size, int builds) {
        long now = level.getGameTime();
        blow = new SpiceBlow(now, now + builds, x, z, level.getRandom().nextIntBetweenInclusive(size.narrowest, size.widest), size);
        laid = false;
        plan(blow.burst(), level.getRandom());
        tellAll(level);
    }

    /** Returns whether there was one to stop. */
    public boolean stop(ServerLevel level) {
        boolean any = blow != null;
        blow = null;
        setDirty();
        tellAll(level);
        return any;
    }

    private void tellAll(ServerLevel level) {
        PacketDistributor.sendToPlayersInDimension(level, new SpicePayload(Optional.ofNullable(blow)));
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        tell(event.getEntity());
    }

    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        tell(event.getEntity());
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        tell(event.getEntity());
    }

    /** Also says so when there is none, or one from another world would stay on screen. */
    private static void tell(Player player) {
        if (player instanceof ServerPlayer listener) {
            PacketDistributor.sendToPlayer(listener, new SpicePayload(Optional.ofNullable(in(listener.level()))));
        }
    }

    /** Only for a player's own game. */
    static void see(SpiceBlow blow) {
        seen = blow;
    }

    public static SpiceBlows load(CompoundTag tag, HolderLookup.Provider registries) {
        var blows = new SpiceBlows();
        blows.next = tag.contains("Next") ? tag.getLong("Next") : -1;
        if (tag.contains("Blow")) {
            CompoundTag saved = tag.getCompound("Blow");
            blows.blow = new SpiceBlow(saved.getLong("Start"), saved.getLong("Burst"), saved.getInt("X"), saved.getInt("Z"), saved.getInt("Radius"),
                    SpiceSize.byName(saved.getString("Size")));
            blows.laid = saved.getBoolean("Laid");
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
            saved.putString("Size", blow.size().getSerializedName());
            saved.putBoolean("Laid", laid);
            tag.put("Blow", saved);
        }
        return tag;
    }
}
