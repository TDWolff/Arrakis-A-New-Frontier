package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.tent.Stilltent;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What a storm does to the air around the camera: how far one can see, what colour it is and how loud. */
final class StormView {
    /** How many blocks can be seen in the open, behind something solid, and under a roof. */
    private static final float OPEN = 6;
    private static final float BEHIND = 14;
    private static final float INDOORS = 17;
    /** Fog only hides everything a little further out than it seems to. */
    private static final float FOG_REACH = 1.25F;

    /** The sky starts to darken when the wall is this close. */
    private static final double LOOMS = 560;
    private static final double LEAVES = 160;
    private static final int SOUND_RETRY = 40;

    /** How much of a storm gets into a tent. */
    private static final float THROUGH_CLOTH = 0.25F;

    private static final int DUST = 0xA9632C;
    private static final int TINT = 0x5A2F12;

    static Sandstorm storm;
    static boolean sheltered;
    static boolean roofed;

    /** How thick the sand is in the air, and how far one can see through it. Both follow the storm smoothly. */
    private static float air;
    private static float lastAir;
    private static float see = OPEN;
    private static float lastSee = OPEN;
    /** How much of the outside light reaches the camera. */
    private static float daylight = 1;
    /** From 0 to 1 as the wall comes closer. */
    private static float near;

    private static StormWind roar;
    private static StormWind hiss;
    private static int retry;

    private StormView() {}

    static void tick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        lastAir = air;
        lastSee = see;
        if (level == null || minecraft.getCameraEntity() == null) {
            storm = null;
            air = lastAir = near = 0;
            StormDust.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        storm = Sandstorms.in(level);
        if (storm == null) {
            air = Math.max(0, air - 0.02F);
            near = Math.max(0, near - 0.02F);
            StormDust.clear();
            return;
        }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        BlockPos pos = BlockPos.containing(eye);
        double time = level.getGameTime();
        double depth = storm.depth(eye.x, eye.z, time);
        double strength = storm.strength(eye.x, eye.z, time);
        boolean inTent = minecraft.getCameraEntity() instanceof Player player && Stilltent.around(player) != null;
        sheltered = inTent || Sandstorms.isSheltered(level, storm, eye);
        roofed = inTent || level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > eye.y;
        // Deep inside a cave or a house the air stays clear.
        float outside = inTent ? THROUGH_CLOTH : roofed ? (float) Sandstorm.smooth(level.getBrightness(LightLayer.SKY, pos) / 6.0) : 1;
        daylight += (outside - daylight) * 0.1F;
        air += ((float) strength * (sheltered && roofed ? outside : 1) - air) * 0.15F;
        see += ((!sheltered ? OPEN : roofed ? INDOORS : BEHIND) - see) * 0.12F;
        double close = depth < 0 ? 1 + depth / LOOMS : depth > Sandstorm.LENGTH ? 1 - (depth - Sandstorm.LENGTH) / LEAVES : 1;
        near = (float) (Mth.clamp(close, 0, 1) * storm.remaining(time));
        StormDust.tick(level, storm, eye, Math.max(air, near > 0.7F && depth < 0 ? (near - 0.7F) * 1.2F : 0));
        if (retry-- <= 0) {
            retry = SOUND_RETRY;
            roar = keepPlaying(minecraft, roar, false);
            hiss = keepPlaying(minecraft, hiss, true);
        }
    }

    private static StormWind keepPlaying(Minecraft minecraft, StormWind sound, boolean sand) {
        if (sound != null && !sound.isStopped() && minecraft.getSoundManager().isActive(sound)) {
            return sound;
        }
        var fresh = new StormWind(sand);
        minecraft.getSoundManager().play(fresh);
        return fresh;
    }

    static float air(float partial) {
        return Mth.lerp(partial, lastAir, air);
    }

    static float near() {
        return near;
    }

    /** Whether the sand is too thick for the sun, moon and stars to show. */
    static boolean hidesSky() {
        return air > 0.2F;
    }

    /** How bright dust is at this time of day. */
    static float light(ClientLevel level, float partial) {
        return 0.12F + 0.88F * Mth.clamp((level.getSkyDarken(partial) - 0.2F) / 0.8F, 0, 1);
    }

    static void fogDistance(ViewportEvent.RenderFog event) {
        float air = air((float) event.getPartialTick());
        if (air < 0.005F || event.getType() != FogType.NONE) {
            return;
        }
        float share = (float) Math.pow(air, 0.6);
        float see = Mth.lerp((float) event.getPartialTick(), lastSee, StormView.see);
        float far = Math.min(event.getFarPlaneDistance(), closer(event.getFarPlaneDistance(), see * FOG_REACH, share));
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), closer(Math.max(1, event.getNearPlaneDistance()), see * 0.08F, share)));
        event.setCanceled(true);
    }

    /** Every step brings it closer by the same share, so that it closes in evenly from hundreds of blocks to a few. */
    private static float closer(float from, float to, float share) {
        return (float) (from * Math.pow(to / from, share));
    }

    static void fogColour(ViewportEvent.ComputeFogColor event) {
        float partial = (float) event.getPartialTick();
        ClientLevel level = Minecraft.getInstance().level;
        float share = Math.max(air(partial), near * near * 0.5F * daylight);
        if (share < 0.005F || level == null || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        float light = light(level, partial);
        event.setRed(Mth.lerp(share, event.getRed(), (DUST >> 16 & 255) / 255F * light));
        event.setGreen(Mth.lerp(share, event.getGreen(), (DUST >> 8 & 255) / 255F * light));
        event.setBlue(Mth.lerp(share, event.getBlue(), (DUST & 255) / 255F * light));
    }

    /** Everything turns brown as the wall blots out the sun. */
    static void tint(GuiGraphics graphics, DeltaTracker delta) {
        int alpha = (int) (255 * 0.22F * near * near * daylight);
        if (alpha > 3 && !Minecraft.getInstance().options.hideGui) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | TINT);
        }
    }
}
