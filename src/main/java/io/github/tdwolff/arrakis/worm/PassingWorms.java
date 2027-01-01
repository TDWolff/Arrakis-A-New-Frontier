package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.SleptNights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Comparator;
import java.util.List;

/** Worms that are only on their way somewhere. They race past a player out on the sand, and only turn on those who are too loud. */
public final class PassingWorms extends SavedData {
    private static final Factory<PassingWorms> FACTORY = new Factory<>(PassingWorms::new, PassingWorms::load);
    private static final String NAME = "arrakis_passing_worms";
    private static final int DAY = 24000;
    private static final int CHECK_TICKS = 20;

    /** They never come closer to anyone than this many blocks. */
    public static final double DISTANCE = 40;
    /** How near one has to be for noise to scare it off. */
    public static final double EARSHOT = 150;
    /** How much likelier it is that a worm comes for a player whom one has noticed in passing. */
    public static final double WARY = 1.5;

    /** How much further out than necessary they pass, at least and at most. */
    private static final double LEAST_SPARE = 12;
    private static final double MOST_SPARE = 32;
    /** How far before the closest point they come up. */
    private static final double RUN_UP = 100;
    private static final int TRIES = 32;
    private static final float ADULT_CHANCE = 0.35F;
    private static final float GRANDFATHER_CHANCE = 0.02F;
    /** Sand has to be open this widely around a player, from 0 to 1. */
    private static final float OPEN = 0.5F;
    /** Another worm this close is enough excitement. */
    private static final double CROWDED = 250;

    /** When the next one is due, counting nights slept through, or -1 if that is still to be decided. */
    private long next = -1;

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % CHECK_TICKS == 0
                && level.dimensionTypeRegistration().is(WormHearing.WORM_TERRITORY)) {
            level.getDataStorage().computeIfAbsent(FACTORY, NAME).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime() + SleptNights.of(level).ticks();
        if (!isDue(now, level.getRandom())) {
            return;
        }
        // It waits until someone is out there to see it.
        List<ServerPlayer> out = level.getPlayers(player -> !player.isSpectator() && isOut(level, player));
        if (!out.isEmpty() && send(level, out.get(level.getRandom().nextInt(out.size())), null) != null) {
            plan(now, level.getRandom());
        }
    }

    /** Whether it is time for one. */
    public boolean isDue(long time, RandomSource random) {
        // A time further off than any wait can be means that the clock was set back.
        if (next < 0 || next > time + gap(1)) {
            plan(time, random);
        }
        return time >= next;
    }

    private void plan(long time, RandomSource random) {
        next = time + gap(random.nextDouble());
        setDirty();
    }

    /** Somewhere between half as long as usual and half as long again. */
    private static long gap(double part) {
        return (long) (ArrakisConfig.PASSING_DAYS.get() * DAY * (0.5 + part));
    }

    private static boolean isOut(ServerLevel level, Player player) {
        return WormHearing.isHeardThrough(level, player.getOnPos()) && WormTerrain.openness(level, player.position()) >= OPEN
                && !Sandstorms.isFierce(level, player.getX(), player.getZ())
                && level.getEntities(ArrakisEntities.WORM.get(), worm -> worm.distanceToSqr(player) < CROWDED * CROWDED).isEmpty();
    }

    /**
     * Sends one past a player. Returns null if there is no room for it.
     *
     * @param age null for a random one
     */
    public static WormEntity send(ServerLevel level, Player player, WormAge age) {
        RandomSource random = level.getRandom();
        WormAge sent = age != null ? age : pick(random, level.getBiome(player.blockPosition()).is(WormSpawner.DEEP_DESERT));
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            var ahead = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            var side = new Vec3(-ahead.z, 0, ahead.x);
            double spare = LEAST_SPARE + random.nextDouble() * (MOST_SPARE - LEAST_SPARE);
            Vec3 closest = player.position().add(side.scale(clearance(sent) + spare));
            Vec3 start = closest.subtract(ahead.scale(RUN_UP));
            if (!level.isPositionEntityTicking(BlockPos.containing(start)) || !WormTerrain.isOpenSand(level, start, ahead, sent)
                    || !WormTerrain.isOpenSand(level, closest, ahead, sent) || isClose(level, start, clearance(sent) + LEAST_SPARE)) {
                continue;
            }
            WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
            worm.setAge(sent);
            worm.setPos(start.x, WormTerrain.height(level, start.x, start.z), start.z);
            worm.passBy(closest);
            level.addFreshEntity(worm);
            return worm;
        }
        return null;
    }

    public static WormAge pick(RandomSource random, boolean deepDesert) {
        if (deepDesert && random.nextFloat() < GRANDFATHER_CHANCE) {
            return WormAge.GRANDFATHER;
        }
        return random.nextFloat() < ADULT_CHANCE ? WormAge.ADULT : WormAge.JUVENILE;
    }

    /** How far the middle of a worm keeps from people, so that none of it comes too close. */
    public static double clearance(WormAge age) {
        return DISTANCE + age.width * 0.5;
    }

    private static boolean isClose(ServerLevel level, Vec3 place, double distance) {
        return level.players().stream().anyMatch(player -> !player.isSpectator() && player.position().subtract(place).horizontalDistance() < distance);
    }

    /** The passing worms that can hear a player and have not gone under yet, nearest first. */
    static List<WormEntity> inEarshot(ServerLevel level, Player player) {
        return level.getEntities(ArrakisEntities.WORM.get(), worm -> worm.isPassing() && !worm.isDiving() && worm.distanceToSqr(player) < EARSHOT * EARSHOT)
                .stream().<WormEntity>map(worm -> worm).sorted(Comparator.comparingDouble(worm -> worm.distanceToSqr(player))).toList();
    }

    /** The nearest turns on a player who has been heard, unless another worm is already after them. The rest dive. */
    static void react(ServerLevel level, Player player, List<WormEntity> passing) {
        boolean turns = player.getData(ArrakisAttachments.WORM_NOISE).heard() && WormSpawner.nearestWorm(level, player.position()) == null;
        for (WormEntity worm : passing) {
            if (turns) {
                worm.turnOn(player);
                turns = false;
            } else {
                worm.scare();
            }
        }
    }

    public static PassingWorms load(CompoundTag tag, HolderLookup.Provider registries) {
        var worms = new PassingWorms();
        worms.next = tag.contains("Next") ? tag.getLong("Next") : -1;
        return worms;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("Next", next);
        return tag;
    }
}
