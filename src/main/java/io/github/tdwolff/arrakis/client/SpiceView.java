package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.spice.SpiceBlows;
import io.github.tdwolff.arrakis.spice.SpiceSize;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.worm.SandHazeOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What a spice blow does to a player's screen: it shakes, harder the closer they are. */
final class SpiceView {
    /** Blocks from which the rumbling, and the blow itself, can no longer be felt. These are for a large one. */
    private static final double RUMBLE_REACH = 260;
    private static final double BLOW_REACH = 900;
    /** Degrees. */
    private static final double RUMBLE_SHAKE = 0.5;
    private static final double BLOW_SHAKE = 2.6;
    private static final double SETTLES = 7 * 20;
    /** Blocks per tick. */
    private static final double SOUND_SPEED = 17;
    private static final int SOUND_RETRY = 40;
    private static final double DUST_REACH = 160;
    private static final double BURST_REACH = 300;

    static SpiceBlow blow;
    private static double rumble;
    private static double lastRumble;
    private static double shake;
    private static double lastShake;

    /** Whether the blow has yet to go off. */
    private static boolean waiting;
    private static SpiceRumble sound;
    private static int retry;

    private SpiceView() {}

    static void tick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level != null && minecraft.isPaused()) {
            return;
        }
        lastRumble = rumble;
        lastShake = shake;
        blow = level == null ? null : SpiceBlows.in(level);
        if (blow == null) {
            rumble = shake = 0;
            waiting = false;
            return;
        }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        double distance = blow.distance(eye.x, eye.z);
        double time = level.getGameTime();
        double power = blow.size().power;
        double reach = BLOW_REACH * power;
        rumble += (blow.rumble(time) * Sandstorm.smooth(1 - distance / (RUMBLE_REACH * power)) * power - rumble) * 0.15;
        double since = time - blow.burst();
        // Never quite nothing within reach, so that everyone who can see the plume looks up.
        double felt = since < 0 || distance > reach ? 0 : Math.max(0.12, Sandstorm.smooth(1 - distance / reach));
        // The shockwave of a large one brings the shaking with it.
        double shaken = since - delay(distance);
        shake = shaken < 0 ? 0 : felt * power * Math.max(0, 1 - shaken / (SETTLES * power));
        if (since < 0) {
            growl(minecraft);
            if (distance < DUST_REACH) {
                stir(level, blow.rumble(time));
            }
            waiting = true;
        } else if (waiting) {
            waiting = false;
            if (felt > 0) {
                boom(minecraft, distance, reach, felt);
            }
            if (distance < BURST_REACH) {
                burst(level, power);
            }
        }
    }

    /** Dust jumps off the ground that is about to go, so that anyone standing on it can see how far to run. */
    private static void stir(ClientLevel level, double strength) {
        RandomSource random = level.getRandom();
        for (double puffs = strength * 7; puffs > random.nextDouble(); puffs--) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = Math.sqrt(random.nextDouble()) * blow.radius();
            double x = blow.x() + 0.5 + Math.cos(angle) * out;
            double z = blow.z() + 0.5 + Math.sin(angle) * out;
            if (!level.hasChunkAt(Mth.floor(x), Mth.floor(z))) {
                continue;
            }
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (random.nextInt(3) == 0) {
                level.addParticle(new SandHazeOptions(1 + random.nextFloat() * 1.6F, 20 + random.nextInt(25)), true, x, y + 0.2, z,
                        0, 0.03 + strength * 0.1 * random.nextDouble(), 0);
            } else {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ArrakisBlocks.DUNE_SAND.get().defaultBlockState()), true,
                        x, y + 0.1, z, 0, 0.1 + strength * 0.25 * random.nextDouble(), 0);
            }
        }
    }

    /** The blast itself: fire and smoke along the ground, and clods of spice hurled out to all sides. */
    private static void burst(ClientLevel level, double power) {
        if (!level.hasChunkAt(blow.x(), blow.z())) {
            return;
        }
        RandomSource random = level.getRandom();
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blow.x(), blow.z()) + 0.5;
        var clod = new BlockParticleOption(ParticleTypes.BLOCK, SpiceBlocks.SPICE_SAND.get().defaultBlockState());
        for (int i = 0; i < 700 * power; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = Math.sqrt(random.nextDouble()) * blow.radius();
            double x = blow.x() + 0.5 + Math.cos(angle) * out;
            double z = blow.z() + 0.5 + Math.sin(angle) * out;
            double force = (0.2 + random.nextDouble() * 0.8) * (0.6 + power);
            if (i % 12 == 0) {
                level.addParticle(ParticleTypes.EXPLOSION, true, x, y + random.nextDouble() * 5 * power, z, 0, 0, 0);
            } else if (i % 4 == 0) {
                level.addParticle(i % 8 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, true, x, y, z,
                        Math.cos(angle) * force * 0.4, force * 0.5, Math.sin(angle) * force * 0.4);
            } else {
                // The game gives these a random push of its own, so they are set moving again afterwards.
                Particle thrown = Minecraft.getInstance().particleEngine.createParticle(clod, x, y, z, 0, 0, 0);
                if (thrown != null) {
                    thrown.setParticleSpeed(Math.cos(angle) * force * 0.6, 0.3 + force * 0.8, Math.sin(angle) * force * 0.6);
                    thrown.scale(2.5F);
                    thrown.setLifetime(40 + random.nextInt(40));
                }
            }
        }
    }

    private static void growl(Minecraft minecraft) {
        if (retry-- <= 0) {
            retry = SOUND_RETRY;
            if (sound == null || sound.isStopped() || !minecraft.getSoundManager().isActive(sound)) {
                sound = new SpiceRumble();
                minecraft.getSoundManager().play(sound);
            }
        }
    }

    /** How many ticks the blast takes to get somewhere. */
    private static double delay(double distance) {
        return distance / (blow.size() == SpiceSize.LARGE ? SpiceWave.SPEED : SOUND_SPEED);
    }

    /** Far away it is heard later than it is seen. */
    private static void boom(Minecraft minecraft, double distance, double reach, double felt) {
        minecraft.getSoundManager().playDelayed(new SimpleSoundInstance(ArrakisEntities.blowSound(blow.size()).getLocation(), SoundSource.AMBIENT,
                (float) Math.min(1, 0.25 + felt), (float) (1 - 0.25 * distance / reach), RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, blow.x(), minecraft.gameRenderer.getMainCamera().getPosition().y, blow.z(), false),
                (int) delay(distance));
    }

    /** How hard the ground rumbles under the camera, from 0 to 1. */
    static double rumble() {
        return rumble;
    }

    static void shake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        float partial = (float) event.getPartialTick();
        double size = (Mth.lerp(partial, lastRumble, rumble) * RUMBLE_SHAKE + Mth.lerp(partial, lastShake, shake) * BLOW_SHAKE)
                * minecraft.options.screenEffectScale().get();
        if (size < 0.005 || minecraft.level == null) {
            return;
        }
        // Waves that never line up, so it does not look like a pattern.
        double time = minecraft.level.getGameTime() % 24000 + partial;
        event.setPitch(event.getPitch() + (float) (size * (Math.sin(time * 2.1) + 0.5 * Math.sin(time * 3.7 + 1)) / 1.5));
        event.setYaw(event.getYaw() + (float) (size * 0.7 * (Math.sin(time * 1.7 + 2) + 0.5 * Math.sin(time * 4.3)) / 1.5));
        event.setRoll(event.getRoll() + (float) (size * 0.5 * Math.sin(time * 2.6 + 4)));
    }
}
