package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.spice.SpiceSize;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The shockwave of a large blow: a pale ring that races out over the dunes, tearing up dust as it goes. */
final class SpiceWave {
    /** Blocks per tick, which is 90 a second. The shake and the boom travel with it. */
    static final double SPEED = 4.5;
    /** It has faded away by the time it gets this far. */
    private static final double REACH = 480;
    private static final int PARTS = 128;
    private static final int PUFFS = 420;
    private static final double UNKNOWN_GROUND = 64;
    /** The heated air right behind the front. */
    private static final double TRAIL = 26;

    /** Direction, distance behind the front, height from 0 to 1, size, shade. */
    private static final float[][] DUST = new float[PUFFS][];

    static {
        var random = RandomSource.create(33);
        for (int i = 0; i < PUFFS; i++) {
            DUST[i] = new float[] {(i + random.nextFloat()) / PUFFS * Mth.TWO_PI, random.nextFloat() * random.nextFloat(), random.nextFloat(),
                    Mth.lerp(random.nextFloat(), 0.7F, 1.4F), random.nextFloat()};
        }
    }

    private SpiceWave() {}

    static void render(RenderLevelStageEvent event) {
        SpiceBlow blow = SpiceView.blow;
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || blow == null || level == null || blow.size() != SpiceSize.LARGE) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double front = (level.getGameTime() + partial - blow.burst()) * SPEED;
        if (front <= 0 || front >= REACH) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float fades = (float) Math.pow(1 - front / REACH, 0.8) * (1 - StormView.air(partial));
        float light = StormView.light(level, partial);
        double height = 7 + 9 * Sandstorm.smooth(front / 90);
        // Anything further off than the land is drawn closer and smaller, which looks the same and is never cut off.
        double furthest = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 1.5;
        double[] ground = ground(level, blow, front);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder ring = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int edge = StormDust.colour(0xFFF1D2, Math.max(light, 0.3F), fades * 0.85F);
        int clear = StormDust.colour(0xF0CF9A, light, 0);
        double inside = Math.max(0, front - TRAIL);
        for (int i = 0; i < PARTS; i++) {
            int next = (i + 1) % PARTS;
            // The front stands up like a wall, brightest at its foot.
            corner(ring, blow, eye, i, front, ground[i] - 1, furthest, edge);
            corner(ring, blow, eye, next, front, ground[next] - 1, furthest, edge);
            corner(ring, blow, eye, next, front - 3, ground[next] + height, furthest, clear);
            corner(ring, blow, eye, i, front - 3, ground[i] + height, furthest, clear);
            // And drags a haze over the sand behind it.
            corner(ring, blow, eye, i, front, ground[i] + 1.5, furthest, edge);
            corner(ring, blow, eye, next, front, ground[next] + 1.5, furthest, edge);
            corner(ring, blow, eye, next, inside, ground[next] + 2.5, furthest, clear);
            corner(ring, blow, eye, i, inside, ground[i] + 2.5, furthest, clear);
        }
        StormDust.draw(ring);

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, StormDust.PUFF);
        BufferBuilder dust = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (float[] puff : DUST) {
            double out = Math.max(0, front - 1 - puff[1] * TRAIL);
            double x = blow.x() + 0.5 + Math.cos(puff[0]) * out - eye.x;
            double y = ground[(int) (puff[0] / Mth.TWO_PI * PARTS) % PARTS] + puff[2] * height * 0.7 - eye.y;
            double z = blow.z() + 0.5 + Math.sin(puff[0]) * out - eye.z;
            double distance = Math.sqrt(x * x + y * y + z * z);
            double scale = Math.min(1, furthest / Math.max(1, distance));
            // None of them covers the whole screen as it sweeps past.
            double size = (5 + front * 0.03) * puff[3] * scale * Sandstorm.smooth((distance - 2) / 14);
            if (size > 0.05) {
                StormDust.puff(dust, camera, (float) (x * scale), (float) (y * scale), (float) (z * scale), (float) size / 2,
                        StormDust.colour(StormDust.blend(0xC98645, 0xF3D6A4, puff[4]), light, fades * 0.55F));
            }
        }
        StormDust.draw(dust);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** The height of the land all along the ring, smoothed so that it flows over the dunes. */
    private static double[] ground(ClientLevel level, SpiceBlow blow, double front) {
        double[] raw = new double[PARTS];
        for (int i = 0; i < PARTS; i++) {
            double angle = i * Math.PI * 2 / PARTS;
            int x = Mth.floor(blow.x() + 0.5 + Math.cos(angle) * front);
            int z = Mth.floor(blow.z() + 0.5 + Math.sin(angle) * front);
            raw[i] = level.hasChunkAt(x, z) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : UNKNOWN_GROUND;
        }
        double[] smooth = new double[PARTS];
        for (int i = 0; i < PARTS; i++) {
            smooth[i] = (raw[Math.floorMod(i - 1, PARTS)] + raw[i] * 2 + raw[(i + 1) % PARTS]) / 4;
        }
        return smooth;
    }

    private static void corner(BufferBuilder buffer, SpiceBlow blow, Vec3 eye, int part, double out, double height, double furthest, int colour) {
        double angle = part * Math.PI * 2 / PARTS;
        double x = blow.x() + 0.5 + Math.cos(angle) * Math.max(0, out) - eye.x;
        double y = height - eye.y;
        double z = blow.z() + 0.5 + Math.sin(angle) * Math.max(0, out) - eye.z;
        double scale = Math.min(1, furthest / Math.max(1, Math.sqrt(x * x + y * y + z * z)));
        buffer.addVertex((float) (x * scale), (float) (y * scale), (float) (z * scale)).setColor(colour);
    }
}
