package io.github.tdwolff.arrakis.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.tent.Stilltent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Draws the shell of a stilltent, plate by plate. docs/tent/build.py makes the shape from the sketch. */
final class StilltentRenderer extends EntityRenderer<Stilltent> {
    private static final ResourceLocation SHAPE = Arrakis.id("stilltent/shape.json");
    private static final String DOOR = "door";
    private static final String WINDOW = "window";
    private static final int CORNERS = 4;
    /** x, y, z, u and v. */
    private static final int VALUES = 5;
    /** What is left of the colour of the window when there is no water behind it. */
    private static final float EMPTY = 0.3F;

    private record Plate(float[] corners, Vec3 normal) {}

    private final Map<String, Plate[]> plates = new HashMap<>();

    StilltentRenderer(EntityRendererProvider.Context context) {
        super(context);
        load(context.getResourceManager());
    }

    private void load(ResourceManager resources) {
        try (var reader = resources.openAsReader(SHAPE)) {
            JsonObject parts = JsonParser.parseReader(reader).getAsJsonObject();
            for (String part : parts.keySet()) {
                plates.put(part, parts.getAsJsonArray(part).asList().stream().map(plate -> {
                    var corners = new float[CORNERS * VALUES];
                    for (int i = 0; i < corners.length; i++) {
                        corners[i] = plate.getAsJsonArray().get(i).getAsFloat();
                    }
                    return new Plate(corners, normal(corners));
                }).toArray(Plate[]::new));
            }
        } catch (IOException | RuntimeException exception) {
            Arrakis.LOGGER.error("Could not load the shape of the stilltent", exception);
        }
    }

    /** Points away from the middle of the tent, whichever way round the corners are. */
    private static Vec3 normal(float[] corners) {
        Vec3 a = corner(corners, 0);
        Vec3 c = corner(corners, 2);
        Vec3 normal = c.subtract(a).cross(corner(corners, 3).subtract(corner(corners, 1)));
        Vec3 middle = a.add(c).scale(0.5);
        if (normal.lengthSqr() < 1e-9) {
            return new Vec3(0, 1, 0);
        }
        normal = normal.normalize();
        return normal.dot(new Vec3(middle.x, middle.y - 0.1, middle.z * 0.3)) < 0 ? normal.reverse() : normal;
    }

    private static Vec3 corner(float[] corners, int i) {
        return new Vec3(corners[i * VALUES], corners[i * VALUES + 1], corners[i * VALUES + 2]);
    }

    @Override
    public void render(Stilltent tent, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        // Whoever is inside looks out through the door, or they would see nothing but cloth.
        Minecraft minecraft = Minecraft.getInstance();
        boolean fromInside = minecraft.options.getCameraType().isFirstPerson() && minecraft.player != null && Stilltent.around(minecraft.player) == tent;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        plates.forEach((part, all) -> {
            if (part.equals(DOOR) && fromInside) {
                return;
            }
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(Arrakis.id("textures/entity/stilltent/" + part + ".png")));
            for (int i = 0; i < all.length; i++) {
                int colour = -1;
                if (part.equals(WINDOW)) {
                    // Fills up from the front.
                    float full = Math.clamp((float) tent.water() / Stilltent.CAPACITY * all.length - (all.length - 1 - i), 0, 1);
                    float bright = EMPTY + (1 - EMPTY) * full;
                    colour = FastColor.ARGB32.colorFromFloat(1, bright, bright, bright);
                }
                draw(all[i], pose.last(), buffer, colour, light);
            }
        });
        pose.popPose();
        super.render(tent, yaw, partialTick, pose, buffers, light);
    }

    private static void draw(Plate plate, PoseStack.Pose pose, VertexConsumer buffer, int colour, int light) {
        float[] at = plate.corners;
        for (int i = 0; i < at.length; i += VALUES) {
            buffer.addVertex(pose, at[i], at[i + 1], at[i + 2]).setColor(colour).setUv(at[i + 3], at[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, (float) plate.normal.x, (float) plate.normal.y, (float) plate.normal.z);
        }
    }

    /** The tent is closed around whoever is inside, and too low for the way Minecraft draws them. */
    static void hideOccupant(RenderPlayerEvent.Pre event) {
        if (Stilltent.around(event.getEntity()) != null) {
            event.setCanceled(true);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Stilltent tent) {
        return Arrakis.id("textures/entity/stilltent/hide.png");
    }
}
