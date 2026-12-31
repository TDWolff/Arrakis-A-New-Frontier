package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.SinkholeShape;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import static io.github.tdwolff.arrakis.worm.SinkholeShape.ease;

/**
 * Draws the warning tremble and the mouth: the front end of the travelling worm, seen from above. It is one solid ring
 * that never closes, in the same plates and colours as the back, lined with blunt teeth shaped like the fins.
 */
final class SinkholeRenderer extends EntityRenderer<SinkholeEntity> {
    private static final ResourceLocation SAND = Arrakis.id("textures/block/dune_sand.png");
    private static final ResourceLocation PLATES = Arrakis.id("textures/block/dark_desert_rock.png");

    private static final int SAND_SHADE = 0xFFEBEBEB;
    private static final int SAND_SIDE_SHADE = 0xFFB0B0B0;

    private static final int SIDES = 32;
    private static final int THROAT_RINGS = 7;
    private static final int BLACK = 0xFF060406;
    /** The darkness never rises closer to the rim than this, in mouth radii, so the first teeth always show. */
    private static final float DARKNESS_TOP = -0.15F;

    SinkholeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SinkholeEntity hole) {
        return SAND;
    }

    @Override
    public void render(SinkholeEntity hole, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        SinkholeShape shape = hole.shape();
        double time = hole.time(partialTick);
        if (time < shape.trembleEnd() + 12) {
            drawTremble(hole, shape, time, pose.last(), buffers);
        }
        // The mouth is there from the start, hidden until the sand sinks off it.
        if (time > shape.trembleEnd() && time < shape.end()) {
            drawMouth(hole, shape, time, pose, buffers);
        }
        super.render(hole, yaw, partialTick, pose, buffers, light);
    }

    /** Lifts the top of each sand block by a few pixels. The real blocks stay where they are. */
    private static void drawTremble(SinkholeEntity hole, SinkholeShape shape, double time, PoseStack.Pose pose, MultiBufferSource buffers) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(SAND));
        Level level = hole.level();
        int reach = Mth.ceil(shape.radius());
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int pixels = trembleAt(shape, dx, dz, time);
                if (pixels == 0) {
                    continue;
                }
                int x = hole.getBlockX() + dx;
                int z = hole.getBlockZ() + dz;
                int ground = WormTerrain.height(level, x, z);
                if (!level.getBlockState(pos.set(x, ground - 1, z)).is(ArrakisBlocks.DUNE_SAND.get())) {
                    continue;
                }
                int light = LevelRenderer.getLightColor(level, pos.set(x, ground, z));
                float y = (float) (ground - hole.getY());
                float top = y + pixels / 16F;
                float x0 = dx - 0.5F;
                float z0 = dz - 0.5F;
                quad(buffer, pose, x0, top, z0, x0, top, z0 + 1, x0 + 1, top, z0 + 1, x0 + 1, top, z0, 1, 1, SAND_SHADE, light, 0, 1, 0);
                float height = pixels / 16F;
                if (trembleAt(shape, dx - 1, dz, time) < pixels) {
                    quad(buffer, pose, x0, y, z0, x0, y, z0 + 1, x0, top, z0 + 1, x0, top, z0, 1, height, SAND_SIDE_SHADE, light, 0, 1, 0);
                }
                if (trembleAt(shape, dx + 1, dz, time) < pixels) {
                    quad(buffer, pose, x0 + 1, y, z0, x0 + 1, y, z0 + 1, x0 + 1, top, z0 + 1, x0 + 1, top, z0, 1, height, SAND_SIDE_SHADE, light, 0, 1, 0);
                }
                if (trembleAt(shape, dx, dz - 1, time) < pixels) {
                    quad(buffer, pose, x0, y, z0, x0 + 1, y, z0, x0 + 1, top, z0, x0, top, z0, 1, height, SAND_SIDE_SHADE, light, 0, 1, 0);
                }
                if (trembleAt(shape, dx, dz + 1, time) < pixels) {
                    quad(buffer, pose, x0, y, z0 + 1, x0 + 1, y, z0 + 1, x0 + 1, top, z0 + 1, x0, top, z0 + 1, 1, height, SAND_SIDE_SHADE, light, 0, 1, 0);
                }
            }
        }
    }

    private static int trembleAt(SinkholeShape shape, int dx, int dz, double time) {
        return shape.trembleAt(Math.sqrt(dx * dx + dz * dz), Math.atan2(dz, dx), time);
    }

    private static void drawMouth(SinkholeEntity hole, SinkholeShape shape, double time, PoseStack pose, MultiBufferSource buffers) {
        float r = (float) shape.mouth();
        int light = LevelRenderer.getLightColor(hole.level(), BlockPos.containing(hole.getX(), hole.getY() + 2, hole.getZ()));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(PLATES));
        pose.pushPose();
        pose.translate(0, -shape.mouthDepth(time), 0);
        drawLip(r, true, pose.last(), buffer, light);
        drawSkirt(r, (float) (shape.lid() - shape.ledge()), pose.last(), buffer, light);
        float depth = (float) (shape.fullDepth() - shape.lid()) - 0.03F;
        float darkness = -depth;
        if (time > shape.closeAt()) {
            // As the worm sinks, the ground comes up inside its mouth. The darkness stays above it, so the mouth is
            // always a black hole, until the sand closes over the top.
            double ground = highestGroundInside(hole, shape) - hole.getY() + shape.mouthDepth(time) + 0.05;
            darkness = Mth.clamp((float) ground, -depth, r * DARKNESS_TOP);
        }
        drawThroat(r, depth, darkness, time, pose, buffer, light);
        pose.popPose();
    }

    private static int highestGroundInside(SinkholeEntity hole, SinkholeShape shape) {
        int reach = Mth.ceil(shape.shaftRadius());
        int highest = Integer.MIN_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz < Mth.square(shape.shaftRadius())) {
                    highest = Math.max(highest, WormTerrain.height(hole.level(), hole.getBlockX() + dx, hole.getBlockZ() + dz));
                }
            }
        }
        return highest;
    }

    /** Plates spreading out from under the lip into the sand, covering the corners that square blocks leave open. */
    private static void drawSkirt(float r, float ledge, PoseStack.Pose pose, VertexConsumer buffer, int light) {
        float middle = r + 0.95F;
        float edge = r + 1.7F;
        band(buffer, pose, r * 1.05F, Math.max(r * 0.12F, ledge + 0.3F), WormRenderer.HIDE, middle, ledge + 0.16F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, middle, ledge + 0.16F, WormRenderer.RIM, middle + 0.12F, ledge + 0.1F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, middle + 0.12F, ledge + 0.1F, WormRenderer.HIDE, edge, ledge - 0.25F, WormRenderer.HIDE, 1, light);
    }

    /** The outside: overlapping rings of plates with pale rims, like those along the back, rounding over into the mouth. */
    static void drawLip(float r, boolean collar, PoseStack.Pose pose, VertexConsumer buffer, int light) {
        // On a travelling worm the rings of the body run right up to the lip instead.
        if (collar) {
            band(buffer, pose, r * 1.17F, -r * 0.9F, WormRenderer.HIDE, r * 1.10F, -r * 0.42F, WormRenderer.HIDE, 1, light);
        }
        band(buffer, pose, r * 1.10F, -r * 0.42F, WormRenderer.GAP, r * 1.17F, -r * 0.40F, WormRenderer.RIM, 1, light);
        band(buffer, pose, r * 1.17F, -r * 0.40F, WormRenderer.RIM, r * 1.16F, -r * 0.32F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, r * 1.16F, -r * 0.32F, WormRenderer.HIDE, r * 1.07F, r * 0.08F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, r * 1.07F, r * 0.08F, WormRenderer.GAP, r * 1.13F, r * 0.11F, WormRenderer.RIM, 1, light);
        band(buffer, pose, r * 1.13F, r * 0.11F, WormRenderer.RIM, r * 1.09F, r * 0.20F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, r * 1.09F, r * 0.20F, WormRenderer.HIDE, r * 1.00F, r * 0.26F, WormRenderer.HIDE, 1, light);
        band(buffer, pose, r * 1.00F, r * 0.26F, WormRenderer.HIDE, r * 0.92F, r * 0.20F, WormRenderer.RIM, 1, light);
    }

    /**
     * The inside: narrowing rings with staggered rows of teeth, darker the deeper they go. Neighbouring rings grind.
     *
     * @param darkness height of the black that fills the throat; everything below it is hidden
     */
    static void drawThroat(float r, float depth, float darkness, double time, PoseStack pose, VertexConsumer buffer, int light) {
        float top = r * 0.20F;
        float height = (depth + top) / THROAT_RINGS;
        for (int ring = 0; ring < THROAT_RINGS; ring++) {
            float shade = 1 - 0.11F * ring;
            float outer = r * (0.92F - 0.055F * ring);
            float y = top - ring * height;
            band(buffer, pose.last(), outer, y, shade(WormRenderer.RIM, shade), outer * 0.99F, y - height * 0.14F, shade(WormRenderer.HIDE, shade), -1, light);
            band(buffer, pose.last(), outer * 0.99F, y - height * 0.14F, shade(WormRenderer.HIDE, shade), outer - r * 0.055F, y - height,
                    shade(WormRenderer.GAP, shade), -1, light);
            // Each ring holds two staggered rows, so the gaps in one are filled by the other.
            int count = 2 * (20 - ring * 2);
            float turn = (float) (time * (ring % 2 == 0 ? 0.035 : -0.035));
            for (int tooth = 0; tooth < count; tooth++) {
                // Long teeth above and shorter ones below, like the two rows of fins on the back.
                boolean upper = tooth % 2 == 0;
                // Worn unevenly, but the same way every time it is drawn.
                float wear = Mth.frac(Mth.sin(ring * 12.9F + tooth * 78.2F) * 437.5F);
                float length = r * (upper ? 0.32F : 0.24F) * (0.8F + 0.4F * wear);
                float wide = outer * Mth.TWO_PI / count * 0.74F;
                float thick = Math.min(height * 0.3F, r * 0.105F);
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation(tooth * Mth.TWO_PI / count + turn));
                pose.translate(outer - r * 0.02F, y - height * (upper ? 0.32F : 0.74F), 0);
                pose.mulPose(Axis.YP.rotation((wear - 0.5F) * 0.35F));
                pose.mulPose(Axis.ZP.rotation(0.12F));
                // Three pieces, each bent further down than the last: a hook that lets prey in but not out.
                box(buffer, pose.last(), length * 0.5F, thick, wide, -length * 0.25F, 0, 0, shade(WormRenderer.HIDE, shade), light);
                pose.translate(-length * 0.46F, 0, 0);
                pose.mulPose(Axis.ZP.rotation(0.35F));
                box(buffer, pose.last(), length * 0.38F, thick * 0.8F, wide * 0.72F, -length * 0.17F, 0, 0, shade(WormRenderer.HIDE, shade), light);
                pose.translate(-length * 0.32F, 0, 0);
                pose.mulPose(Axis.ZP.rotation(0.4F));
                box(buffer, pose.last(), length * 0.26F, thick * 0.6F, wide * 0.48F, -length * 0.11F, 0, 0, shade(WormRenderer.RIM, shade), light);
                pose.popPose();
            }
        }
        // Round, so that no corner can poke out through the neck, and as wide as the throat is at that height.
        float wall = r * (0.94F - 0.055F * (top - darkness) / height);
        band(buffer, pose.last(), wall, darkness, BLACK, 0, darkness, BLACK, -1, light);
    }

    /** One course of a round wall. Facing is 1 for the outside and -1 for the inside. */
    private static void band(VertexConsumer buffer, PoseStack.Pose pose, float radius0, float y0, int color0, float radius1, float y1, int color1,
                             int facing, int light) {
        float length = Mth.sqrt(Mth.square(radius1 - radius0) + Mth.square(y1 - y0));
        // Leans the normal with the slope of the wall.
        float out = facing * Math.abs(y1 - y0) / length;
        float up = Math.max(0.15F, Math.abs(radius1 - radius0) / length);
        for (int side = 0; side < SIDES; side++) {
            float a = side * Mth.TWO_PI / SIDES;
            float b = (side + 1) * Mth.TWO_PI / SIDES;
            float u0 = a * radius0;
            float u1 = b * radius0;
            vertex(buffer, pose, Mth.cos(a) * radius0, y0, Mth.sin(a) * radius0, u0, 0, color0, light, Mth.cos(a) * out, up, Mth.sin(a) * out);
            vertex(buffer, pose, Mth.cos(b) * radius0, y0, Mth.sin(b) * radius0, u1, 0, color0, light, Mth.cos(b) * out, up, Mth.sin(b) * out);
            vertex(buffer, pose, Mth.cos(b) * radius1, y1, Mth.sin(b) * radius1, u1, length, color1, light, Mth.cos(b) * out, up, Mth.sin(b) * out);
            vertex(buffer, pose, Mth.cos(a) * radius1, y1, Mth.sin(a) * radius1, u0, length, color1, light, Mth.cos(a) * out, up, Mth.sin(a) * out);
        }
    }

    private static int shade(int color, float shade) {
        int red = (int) ((color >> 16 & 255) * shade);
        int green = (int) ((color >> 8 & 255) * shade);
        int blue = (int) ((color & 255) * shade);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** A box around a centre point, textured at one repeat per block. */
    private static void box(VertexConsumer buffer, PoseStack.Pose pose, float w, float h, float d, float x, float y, float z, int color, int light) {
        float x0 = x - w / 2, x1 = x + w / 2, y0 = y - h / 2, y1 = y + h / 2, z0 = z - d / 2, z1 = z + d / 2;
        quad(buffer, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, d, w, color, light, 0, 1, 0);
        quad(buffer, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, d, w, color, light, 0, -1, 0);
        quad(buffer, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, d, h, color, light, -1, 0, 0);
        quad(buffer, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, d, h, color, light, 1, 0, 0);
        quad(buffer, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, w, h, color, light, 0, 0, -1);
        quad(buffer, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, w, h, color, light, 0, 0, 1);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float u, float v, int color, int light,
                             float nx, float ny, float nz) {
        vertex(buffer, pose, ax, ay, az, 0, v, color, light, nx, ny, nz);
        vertex(buffer, pose, bx, by, bz, u, v, color, light, nx, ny, nz);
        vertex(buffer, pose, cx, cy, cz, u, 0, color, light, nx, ny, nz);
        vertex(buffer, pose, dx, dy, dz, 0, 0, color, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color, int light,
                               float nx, float ny, float nz) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
