package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The drumming under someone who moves over drum sand, on foot or riding. It follows how fast they go rather than each
 * step: louder and quicker at a sprint, next to nothing at a sneak, and it dies away when they stop.
 */
final class DrumSandSound extends AbstractTickableSoundInstance {
    /** Blocks per tick. */
    private static final double SPRINT = 0.28;
    private static final double STILL = 0.02;
    /** How far below someone in mid-jump to look for it. Hopping across changes nothing, but jumping off ends it. */
    private static final int HOP_HEIGHT = 5;
    private static final int QUIET_TICKS = 30;
    private static final double HEARD_FROM = 40;
    /** Beats in each second of the recording. */
    private static final float BEATS = 1 / 0.56F;

    private static final Map<Player, DrumSandSound> PLAYING = new WeakHashMap<>();

    private final Player player;
    private int quiet;
    private float beat;

    private DrumSandSound(Player player) {
        super(ArrakisEntities.DRUM_SAND.get(), SoundSource.BLOCKS, RandomSource.create());
        this.player = player;
        looping = true;
        delay = 0;
        volume = 0.01F;
        follow();
    }

    static void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) {
            PLAYING.clear();
            return;
        }
        for (Iterator<DrumSandSound> all = PLAYING.values().iterator(); all.hasNext(); ) {
            DrumSandSound sound = all.next();
            if (sound.isStopped() || !minecraft.getSoundManager().isActive(sound)) {
                all.remove();
            }
        }
        if (minecraft.isPaused()) {
            return;
        }
        for (Player player : minecraft.level.players()) {
            if (!player.isSpectator() && !PLAYING.containsKey(player) && player.distanceToSqr(minecraft.player) < HEARD_FROM * HEARD_FROM
                    && player.getRootVehicle().onGround() && isOverDrumSand(player) && speed(player) > STILL) {
                var sound = new DrumSandSound(player);
                PLAYING.put(player, sound);
                minecraft.getSoundManager().play(sound);
            }
        }
    }

    /** How loud it drums under a player, from 0 to 1. */
    static float loudness(Player player) {
        DrumSandSound sound = PLAYING.get(player);
        return sound == null ? 0 : sound.volume;
    }

    /** How hard the latest beat still shakes, from 1 down to 0. */
    static float beat(Player player) {
        DrumSandSound sound = PLAYING.get(player);
        return sound == null ? 0 : 1 - Mth.frac(sound.beat);
    }

    @Override
    public void tick() {
        if (player.isRemoved()) {
            stop();
            return;
        }
        follow();
        beat += pitch * BEATS / 20;
        boolean on = isOverDrumSand(player);
        double speed = on ? speed(player) : 0;
        float wanted = speed < STILL ? 0 : (float) Math.min(1, Math.pow(speed / SPRINT, 1.3));
        volume = Mth.lerp(wanted > volume ? 0.25F : on ? 0.12F : 0.45F, volume, wanted);
        if (wanted > 0) {
            pitch = Mth.lerp(0.1F, pitch, 0.8F + 0.35F * wanted);
        }
        quiet = volume < 0.01F ? quiet + 1 : 0;
        if (quiet > QUIET_TICKS) {
            stop();
        }
    }

    private void follow() {
        x = player.getX();
        y = player.getY();
        z = player.getZ();
    }

    /** Whether it is the first thing beneath someone. On the ground that is what they stand on. */
    private static boolean isOverDrumSand(Player player) {
        Entity walker = player.getRootVehicle();
        var pos = walker.getOnPos().mutable();
        int reach = walker.onGround() ? 1 : HOP_HEIGHT;
        for (int i = 0; i < reach; i++, pos.move(0, -1, 0)) {
            var state = player.level().getBlockState(pos);
            if (!state.getCollisionShape(player.level(), pos).isEmpty()) {
                return state.is(ArrakisBlocks.DRUM_SAND);
            }
        }
        return false;
    }

    private static double speed(Player player) {
        Entity walker = player.getRootVehicle();
        return Math.hypot(walker.getX() - walker.xo, walker.getZ() - walker.zo);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
