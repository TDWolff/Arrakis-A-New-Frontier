package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.spice.SpiceBlows;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What a spice blow does to a player's screen: it shakes, harder the closer they are. */
final class SpiceView {
    /** Blocks from which the rumbling, and the blow itself, can no longer be felt. */
    private static final double RUMBLE_REACH = 260;
    private static final double BLOW_REACH = 800;
    /** Degrees. */
    private static final double RUMBLE_SHAKE = 0.45;
    private static final double BLOW_SHAKE = 2.2;
    private static final double SETTLES = 7 * 20;

    static SpiceBlow blow;
    private static double rumble;
    private static double lastRumble;
    private static double shake;
    private static double lastShake;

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
            return;
        }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        double distance = blow.distance(eye.x, eye.z);
        double time = level.getGameTime();
        rumble += (blow.rumble(time) * Sandstorm.smooth(1 - distance / RUMBLE_REACH) - rumble) * 0.15;
        double since = time - blow.burst();
        // Never quite nothing within reach, so that everyone who can see the plume looks up.
        double felt = since < 0 || distance > BLOW_REACH ? 0 : Math.max(0.12, Sandstorm.smooth(1 - distance / BLOW_REACH));
        shake = felt * Math.max(0, 1 - since / SETTLES);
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
