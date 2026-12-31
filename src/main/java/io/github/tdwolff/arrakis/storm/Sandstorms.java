package io.github.tdwolff.arrakis.storm;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.water.SleptNights;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/** Decides when storms come, and keeps the one that is under way. */
public final class Sandstorms extends SavedData {
    /** Dimensions with sandstorms. */
    public static final TagKey<DimensionType> STORMY = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("sandstorms"));

    /** On by default. */
    public static GameRules.Key<GameRules.BooleanValue> rule;

    private static final Factory<Sandstorms> FACTORY = new Factory<>(Sandstorms::new, Sandstorms::load);
    private static final String NAME = "arrakis_sandstorms";
    private static final int DAY = 24000;
    /** Nobody should be able to count down to one, so each chance comes up to half a day early or late. */
    private static final int GIVE = DAY / 2;
    /** How far upwind something solid can stand and still give shelter. */
    private static final double SHELTER_REACH = 14;
    /** The wind comes down at a slight angle, so low walls only shelter those close behind them. */
    private static final double FALL = 0.12;

    /** The storm on this player's own screen. Servers never use it. */
    private static Sandstorm seen;

    private Sandstorm storm;
    /** When there is next a chance of a storm, counting nights slept through, or -1 if that is still to be decided. */
    private long nextChance = -1;

    public static void registerRule() {
        rule = GameRules.register("arrakisSandstorms", GameRules.Category.UPDATES, GameRules.BooleanValue.create(true));
    }

    public static Sandstorms of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The storm crossing a world, or null. */
    public static Sandstorm in(Level level) {
        if (!level.dimensionTypeRegistration().is(STORMY)) {
            return null;
        }
        return level instanceof ServerLevel server ? of(server).storm : seen;
    }

    /** How hard it is storming at a place right now, from 0 to 1. */
    public static double strength(Level level, double x, double z) {
        Sandstorm storm = in(level);
        return storm == null ? 0 : storm.strength(x, z, level.getGameTime());
    }

    /** Whether a storm is loud enough here to drown out everything else. */
    public static boolean isFierce(Level level, double x, double z) {
        return strength(level, x, z) >= Sandstorm.FIERCE;
    }

    /** Whether something solid keeps the wind off a place. */
    public static boolean isSheltered(Level level, Sandstorm storm, Vec3 place) {
        Vec3 upwind = storm.direction().scale(-1).add(0, FALL, 0).normalize().scale(SHELTER_REACH);
        return level.clip(new ClipContext(place, place.add(upwind), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() != HitResult.Type.MISS;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimensionTypeRegistration().is(STORMY)) {
            of(level).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        boolean allowed = level.getGameRules().getBoolean(rule);
        if (storm != null) {
            if (!allowed || storm.isOver(now)) {
                stop(level);
            }
            return;
        }
        // Without anyone there to see it, a storm waits.
        List<ServerPlayer> players = level.getPlayers(player -> !player.isSpectator());
        if (allowed && !players.isEmpty() && isDue(now + SleptNights.of(level).ticks(), level.getRandom())) {
            start(level, players.get(level.getRandom().nextInt(players.size())), Sandstorm.WARNING);
        }
    }

    /**
     * Whether a storm comes now. Every few days there is a chance of one, and if it stays away the next chance is as many
     * days later.
     *
     * @param time the age of the world, with the nights that players slept through
     */
    public boolean isDue(long time, RandomSource random) {
        long days = Math.round(ArrakisConfig.STORM_DAYS.get() * DAY);
        // A time further off than any wait can be means that the clock was set back.
        if (nextChance < 0 || nextChance > time + days + GIVE) {
            planNext(time, days, random);
            return false;
        }
        if (time < nextChance) {
            return false;
        }
        planNext(time, days, random);
        return random.nextDouble() < ArrakisConfig.STORM_CHANCE.get();
    }

    private void planNext(long time, long days, RandomSource random) {
        int give = (int) Math.min(GIVE, days / 2);
        nextChance = time + days + random.nextIntBetweenInclusive(-give, give);
        setDirty();
    }

    /** Sends a storm towards a player from any direction, to arrive in a number of ticks. */
    public void start(ServerLevel level, ServerPlayer target, int arrival) {
        storm = new Sandstorm(level.getGameTime() + arrival - Sandstorm.WARNING, target.getX(), target.getZ(),
                (float) (level.getRandom().nextDouble() * Math.PI * 2));
        setDirty();
        tellAll(level);
    }

    /** Returns whether there was one to stop. */
    public boolean stop(ServerLevel level) {
        boolean any = storm != null;
        storm = null;
        setDirty();
        tellAll(level);
        return any;
    }

    private void tellAll(ServerLevel level) {
        PacketDistributor.sendToPlayersInDimension(level, new StormPayload(Optional.ofNullable(storm)));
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

    /** Also says so when there is none, or a storm from another world would stay on screen. */
    private static void tell(Player player) {
        if (player instanceof ServerPlayer listener) {
            PacketDistributor.sendToPlayer(listener, new StormPayload(Optional.ofNullable(in(listener.level()))));
        }
    }

    /** Only for a player's own game. */
    static void see(Sandstorm storm) {
        seen = storm;
    }

    public static Sandstorms load(CompoundTag tag, HolderLookup.Provider registries) {
        var storms = new Sandstorms();
        storms.nextChance = tag.contains("NextChance") ? tag.getLong("NextChance") : -1;
        if (tag.contains("Storm")) {
            CompoundTag saved = tag.getCompound("Storm");
            storms.storm = new Sandstorm(saved.getLong("Start"), saved.getDouble("X"), saved.getDouble("Z"), saved.getFloat("Heading"));
        }
        return storms;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("NextChance", nextChance);
        if (storm != null) {
            var saved = new CompoundTag();
            saved.putLong("Start", storm.start());
            saved.putDouble("X", storm.x());
            saved.putDouble("Z", storm.z());
            saved.putFloat("Heading", storm.heading());
            tag.put("Storm", saved);
        }
        return tag;
    }
}
