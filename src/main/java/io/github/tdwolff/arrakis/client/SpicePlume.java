package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * The column of sand and spice that a blow throws into the sky, which can be seen from as far as anyone can look. Every puff
 * follows from the time since the burst alone, so nothing has to be kept.
 */
final class SpicePlume {
    private static final int PUFFS = 420;
    /** The height of plume that the sizes below are for. */
    private static final double TALL = 150;
    /** How far the top drifts downwind before it is gone. */
    private static final double DRIFT = 60;
    /** Ticks for which the sand keeps shooting up, and how quickly each puff gets to its height. */
    private static final double JET = 9 * 20;
    private static final double RISE = 45;
    private static final double UNKNOWN_GROUND = 66;

    /** When it shoots up, height from 0 to 1, direction, distance from the middle, size, shade. */
    private static final float[][] PLUME = new float[PUFFS][];

    static {
        var random = RandomSource.create(21);
        for (int i = 0; i < PUFFS; i++) {
            float up = random.nextFloat();
            PLUME[i] = new float[] {(float) (random.nextFloat() * random.nextFloat() * JET), up, random.nextFloat() * Mth.TWO_PI,
                    (float) Math.sqrt(random.nextFloat()), Mth.lerp(random.nextFloat(), 0.7F, 1.3F), random.nextFloat()};
        }
    }

    private SpicePlume() {}

    static void render(RenderLevelStageEvent event) {
        SpiceBlow blow = SpiceView.blow;
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || blow == null || level == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial - blow.burst();
        int lasts = blow.size().plumeTicks;
        // Smaller plumes are the same in every way, only less of it.
        double scaled = blow.size().plume / TALL;
        double fades = 1 - Sandstorm.smooth((time / lasts - 0.45) / 0.55);
        // Inside a storm there is nothing but dust to see.
        float opacity = (float) (fades * (1 - StormView.air(partial)));
        if (time < 0 || opacity < 0.01F) {
            return;
        }
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        double ground = level.hasChunkAt(blow.x(), blow.z()) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, blow.x(), blow.z()) : UNKNOWN_GROUND;
        // Anything further off than the land is drawn closer and smaller, which looks the same and is never cut off.
        double furthest = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 1.5;
        float light = StormView.light(level, partial);

        float[][] seen = new float[PUFFS][];
        int[] colours = new int[PUFFS];
        long[] order = new long[PUFFS];
        int count = 0;
        Vector3f look = camera.getLookVector();
        for (float[] puff : PLUME) {
            double age = time - puff[0] * scaled;
            if (age <= 0) {
                continue;
            }
            double risen = 1 - Math.exp(-age / (RISE * (0.3 + 0.7 * scaled)));
            double up = puff[1] * risen;
            // Narrow at the foot, and spreading into a crown near the top.
            double wide = blow.radius() * (0.45 + 0.25 * risen) + 42 * scaled * Math.pow(up, 3) * (0.4 + 0.6 * Math.min(1, age / 500));
            double out = puff[3] * wide;
            double x = blow.x() + 0.5 + Math.cos(puff[2]) * out + DRIFT * scaled * up * up * time / lasts - eye.x;
            double y = ground + up * blow.size().plume - eye.y;
            double z = blow.z() + 0.5 + Math.sin(puff[2]) * out - eye.z;
            double distance = Math.sqrt(x * x + y * y + z * z);
            double scale = Math.min(1, furthest / Math.max(1, distance));
            // None of them covers the whole screen when it comes close.
            double size = (7 + 24 * up + age * 0.006) * (0.25 + 0.75 * scaled) * puff[4] * scale * Sandstorm.smooth((distance - 3) / 20);
            if (size < 0.05 || (x * look.x + y * look.y + z * look.z) * scale < -size) {
                continue;
            }
            float strength = opacity * (float) Math.min(1, age / 6) * 0.85F;
            // Fresh spice is dark, and the sand it drags along pales as it spreads.
            int colour = StormDust.blend(0x8A3F1C, 0xD99A5E, (float) Mth.clamp(up * 0.55 + puff[5] * 0.45, 0, 1));
            seen[count] = new float[] {(float) (x * scale), (float) (y * scale), (float) (z * scale), (float) size / 2};
            colours[count] = StormDust.colour(colour, light, strength);
            order[count] = (long) (distance * 16) << 32 | count;
            count++;
        }
        Arrays.sort(order, 0, count);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, StormDust.PUFF);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = count - 1; i >= 0; i--) {
            int which = (int) order[i];
            float[] puff = seen[which];
            StormDust.puff(buffer, camera, puff[0], puff[1], puff[2], puff[3], colours[which]);
        }
        StormDust.draw(buffer);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
