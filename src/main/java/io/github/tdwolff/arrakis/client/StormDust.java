package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * Draws a storm: the wall of dust that comes over the horizon, and once inside it the sand and the gusts flying past.
 * Preview: docs/concepts/sandstorm.html.
 */
final class StormDust {
    private static final ResourceLocation PUFF = Arrakis.id("textures/environment/storm_puff.png");

    // ---- the wall ----
    private static final int PUFFS = 1500;
    private static final double TALL = 125;
    /** Just under the lowest sand. */
    private static final double FOOT = 56;
    /** The wall repeats after this many blocks, which is further than anyone can see along it. */
    private static final double WIDE = 1500;
    private static final double THICK = 130;
    /** A dark curtain behind the puffs, so that no sky shows between them. */
    private static final double CURTAIN_BEHIND = 110;
    private static final int CURTAIN_STRIPS = 30;

    /** Distance behind the front, height from 0 to 1, place along the wall, size, turn, speed of its rolling, shade. */
    private static final float[][] WALL = new float[PUFFS][];

    static {
        var random = RandomSource.create(7);
        for (int i = 0; i < PUFFS; i++) {
            float up = (float) Math.pow(random.nextFloat(), 1.25);
            WALL[i] = new float[] {(float) (-random.nextFloat() * THICK - up * up * 55), up, (float) (random.nextFloat() * WIDE),
                    Mth.lerp(random.nextFloat(), 38, 82) * Mth.lerp(up, 0.75F, 1.1F), random.nextFloat() * Mth.TWO_PI,
                    (0.25F + random.nextFloat() * 0.5F) / 20, random.nextFloat()};
        }
    }

    // ---- what flies past ----
    private static final int GRAINS = 900;
    private static final int GUSTS = 60;
    /** They cross a box around the camera from one side to the other. */
    private static final double REACH = 20;
    private static final double GUST_REACH = 26;
    private static final int[] GRAIN_COLOURS = {0xE9BD80, 0xD19A59, 0xB97A3D, 0xF3D6A4};
    private static final int[] GUST_COLOURS = {0xC98645, 0x7A431D, 0xDBA164, 0x92552A};

    private static final Flying[] FLYING = new Flying[GRAINS + GUSTS];
    private static int grains;
    private static int gusts;

    private static final class Flying {
        double x;
        double y;
        double z;
        float speed;
        float size;
        int colour;
        /** Whether it has hit something. It flies on unseen, so everything behind a rock is left in peace. */
        boolean stopped = true;
        boolean placed;
    }

    private StormDust() {}

    static void clear() {
        grains = 0;
        gusts = 0;
    }

    /** @param amount how much sand is in the air, from 0 to 1 */
    static void tick(ClientLevel level, Sandstorm storm, Vec3 eye, float amount) {
        grains = (int) (GRAINS * Math.min(1, amount));
        gusts = amount > 0.4F ? GUSTS : 0;
        if (grains == 0) {
            return;
        }
        Vec3 ahead = storm.direction();
        RandomSource random = level.getRandom();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < FLYING.length; i++) {
            boolean gust = i >= GRAINS;
            if (gust ? i - GRAINS >= gusts : i >= grains) {
                if (FLYING[i] != null) {
                    FLYING[i].placed = false;
                }
                continue;
            }
            Flying it = FLYING[i] == null ? FLYING[i] = new Flying() : FLYING[i];
            double reach = gust ? GUST_REACH : REACH;
            double along = (it.x - eye.x) * ahead.x + (it.z - eye.z) * ahead.z;
            double across = (it.z - eye.z) * ahead.x - (it.x - eye.x) * ahead.z;
            if (!it.placed || Math.abs(along) > reach + 4 || Math.abs(across) > reach + 4 || Math.abs(it.y - eye.y) > 24) {
                // New ones start on the side the wind comes from. The first lot is spread out, so that they don't arrive as one row.
                double back = it.placed ? reach - random.nextDouble() * 3 : reach + random.nextDouble() * reach * 0.2 - random.nextDouble() * reach * 2;
                double side = (random.nextDouble() * 2 - 1) * reach;
                it.x = eye.x - ahead.x * back - ahead.z * side;
                it.z = eye.z - ahead.z * back + ahead.x * side;
                it.y = eye.y - 5 + random.nextDouble() * (gust ? 20 : 17);
                it.speed = gust ? 0.55F + random.nextFloat() * 0.45F : 0.9F + random.nextFloat() * 0.75F;
                it.size = gust ? 5 + random.nextFloat() * 8 : 0.018F + random.nextFloat() * random.nextFloat() * 0.05F;
                it.colour = (gust ? GUST_COLOURS : GRAIN_COLOURS)[i % 4];
                // Until it has flown in from the edge there is no telling whether it could have got here.
                it.stopped = !it.placed && StormView.sheltered || hits(level, pos, it.x, it.y, it.z);
                it.placed = true;
                continue;
            }
            it.stopped |= hits(level, pos, it.x + ahead.x * it.speed / 2, it.y, it.z + ahead.z * it.speed / 2);
            it.x += ahead.x * it.speed;
            it.z += ahead.z * it.speed;
            it.stopped |= hits(level, pos, it.x, it.y, it.z);
        }
    }

    private static boolean hits(ClientLevel level, BlockPos.MutableBlockPos pos, double x, double y, double z) {
        var state = level.getBlockState(pos.set(Mth.floor(x), Mth.floor(y), Mth.floor(z)));
        return !state.isAir() && !state.getCollisionShape(level, pos).isEmpty();
    }

    static void render(RenderLevelStageEvent event) {
        Sandstorm storm = StormView.storm;
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || storm == null || level == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 eye = event.getCamera().getPosition();
        float light = StormView.light(level, partial);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        // From inside, the flying sand hides the wall.
        double seen = (1 - Sandstorm.smooth(storm.strength(eye.x, eye.z, time) / 0.55)) * storm.remaining(time);
        if (seen > 0.01) {
            drawWall(storm, event.getCamera(), eye, time, (float) seen, light * Mth.lerp(StormView.near(), 1, 0.82F));
        }
        if (gusts > 0) {
            drawGusts(storm.direction(), event.getCamera(), eye, partial, StormView.air(partial) * 0.24F, light);
        }
        if (grains > 0) {
            drawGrains(storm.direction(), eye, partial, light);
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** Whichever side of the storm is closer: the front as it comes, or its back as it leaves. */
    private static void drawWall(Sandstorm storm, Camera camera, Vec3 eye, double time, float opacity, float light) {
        double depth = storm.depth(eye.x, eye.z, time);
        boolean leaving = depth > Sandstorm.LENGTH / 2;
        double face = leaving ? depth - Sandstorm.LENGTH : depth;
        int inwards = leaving ? -1 : 1;
        Vec3 ahead = storm.direction();
        double along = eye.z * ahead.x - eye.x * ahead.z;
        // Anything further off than the land is drawn closer and smaller, which looks the same and is never cut off.
        double furthest = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 1.5;

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder curtain = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        double back = face - CURTAIN_BEHIND * inwards;
        for (int i = 0; i < CURTAIN_STRIPS; i++) {
            double left = (i / (double) CURTAIN_STRIPS - 0.5) * WIDE;
            double right = ((i + 1) / (double) CURTAIN_STRIPS - 0.5) * WIDE;
            int low = colour(0x6B3A1B, light, opacity);
            int high = colour(0x9A5C2B, light, opacity);
            curtainCorner(curtain, ahead, back, left, -60 - eye.y, furthest, low);
            curtainCorner(curtain, ahead, back, right, -60 - eye.y, furthest, low);
            curtainCorner(curtain, ahead, back, right, FOOT + TALL * 0.8 - eye.y, furthest, high);
            curtainCorner(curtain, ahead, back, left, FOOT + TALL * 0.8 - eye.y, furthest, high);
        }
        draw(curtain);

        float[] xs = new float[PUFFS];
        float[] ys = new float[PUFFS];
        float[] zs = new float[PUFFS];
        float[] sizes = new float[PUFFS];
        long[] order = new long[PUFFS];
        for (int i = 0; i < PUFFS; i++) {
            float[] puff = WALL[i];
            double roll = time * puff[5] + puff[4];
            double forward = face + (puff[0] + Math.cos(roll) * 7) * inwards;
            double up = FOOT + puff[1] * TALL + Math.sin(roll) * 6 - eye.y;
            double side = Mth.positiveModulo(puff[2] - along + WIDE / 2, WIDE) - WIDE / 2;
            double x = ahead.x * forward - ahead.z * side;
            double z = ahead.z * forward + ahead.x * side;
            double distance = Math.sqrt(x * x + up * up + z * z);
            double scale = Math.min(1, furthest / distance);
            xs[i] = (float) (x * scale);
            ys[i] = (float) (up * scale);
            zs[i] = (float) (z * scale);
            // None of them covers the whole screen when it comes close.
            sizes[i] = (float) (puff[3] * scale * Sandstorm.smooth((distance - 12) / 48));
            order[i] = (long) (distance * 16) << 32 | i;
        }
        Arrays.sort(order);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, PUFF);
        BufferBuilder puffs = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Vector3f look = camera.getLookVector();
        for (int n = PUFFS - 1; n >= 0; n--) {
            int i = (int) order[n];
            if (sizes[i] < 0.1F || xs[i] * look.x + ys[i] * look.y + zs[i] * look.z < -sizes[i]) {
                continue;
            }
            float bright = Mth.clamp(WALL[i][1] * 0.85F + WALL[i][6] * 0.28F, 0, 1);
            puff(puffs, camera, xs[i], ys[i], zs[i], sizes[i] / 2, colour(blend(0x7C4522, 0xE0A865, bright), light, opacity * 0.94F));
        }
        draw(puffs);
    }

    private static void curtainCorner(BufferBuilder buffer, Vec3 ahead, double forward, double side, double up, double furthest, int colour) {
        double x = ahead.x * forward - ahead.z * side;
        double z = ahead.z * forward + ahead.x * side;
        double scale = Math.min(1, furthest / Math.sqrt(x * x + up * up + z * z));
        buffer.addVertex((float) (x * scale), (float) (up * scale), (float) (z * scale)).setColor(colour);
    }

    private static void drawGusts(Vec3 ahead, Camera camera, Vec3 eye, float partial, float opacity, float light) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, PUFF);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = GRAINS; i < GRAINS + gusts; i++) {
            Flying gust = FLYING[i];
            if (gust == null || !gust.placed || gust.stopped) {
                continue;
            }
            float x = (float) (gust.x + ahead.x * gust.speed * (partial - 1) - eye.x);
            float y = (float) (gust.y - eye.y);
            float z = (float) (gust.z + ahead.z * gust.speed * (partial - 1) - eye.z);
            double along = Math.abs(x * ahead.x + z * ahead.z);
            double clear = Sandstorm.smooth((Math.sqrt(x * x + z * z) - 5) / 7) * Sandstorm.smooth((GUST_REACH - along) / 7);
            puff(buffer, camera, x, y, z, gust.size / 2, colour(gust.colour, light, (float) (opacity * clear)));
        }
        draw(buffer);
    }

    private static void drawGrains(Vec3 ahead, Vec3 eye, float partial, float light) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < grains; i++) {
            Flying grain = FLYING[i];
            if (grain == null || !grain.placed || grain.stopped) {
                continue;
            }
            Vec3 at = new Vec3(grain.x + ahead.x * grain.speed * (partial - 1), grain.y, grain.z + ahead.z * grain.speed * (partial - 1)).subtract(eye);
            if (at.lengthSqr() < 5) {
                continue;
            }
            Vec3 half = ahead.scale(grain.size * 4.5 * grain.speed);
            // Turned to face the camera, whatever side it is seen from.
            Vec3 wide = ahead.cross(at).normalize().scale(grain.size / 2);
            int colour = colour(grain.colour, light, 0.9F);
            corner(buffer, at.subtract(half).subtract(wide), colour);
            corner(buffer, at.add(half).subtract(wide), colour);
            corner(buffer, at.add(half).add(wide), colour);
            corner(buffer, at.subtract(half).add(wide), colour);
        }
        draw(buffer);
    }

    private static void corner(BufferBuilder buffer, Vec3 at, int colour) {
        buffer.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(colour);
    }

    private static void puff(BufferBuilder buffer, Camera camera, float x, float y, float z, float half, int colour) {
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        for (int i = 0; i < 4; i++) {
            float a = (i == 0 || i == 3 ? 1 : -1) * half;
            float b = (i < 2 ? -1 : 1) * half;
            buffer.addVertex(x + left.x * a + up.x * b, y + left.y * a + up.y * b, z + left.z * a + up.z * b)
                    .setUv(a > 0 ? 0 : 1, b > 0 ? 0 : 1).setColor(colour);
        }
    }

    private static void draw(BufferBuilder buffer) {
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static int blend(int from, int to, float part) {
        return Mth.lerpInt(part, from >> 16 & 255, to >> 16 & 255) << 16 | Mth.lerpInt(part, from >> 8 & 255, to >> 8 & 255) << 8
                | Mth.lerpInt(part, from & 255, to & 255);
    }

    private static int colour(int colour, float light, float opacity) {
        return (int) (Mth.clamp(opacity, 0, 1) * 255) << 24 | blend(0, colour, Mth.clamp(light, 0, 1));
    }
}
