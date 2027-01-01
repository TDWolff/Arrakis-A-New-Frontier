package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.worm.WormBreach;
import io.github.tdwolff.arrakis.worm.WormEntity;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a travelling worm riding through the real dunes. No blocks change, and the dust around it comes from particles.
 * Distances along and across the body are measured in worm widths.
 */
final class WormRenderer extends EntityRenderer<WormEntity> {
    private static final ResourceLocation PLATES = Arrakis.id("textures/block/dark_desert_rock.png");

    /** How far to look ahead for ground, enough to bend a diving head all the way under. */
    private static final double AHEAD = 2;
    private static final double AHEAD_STEP = WormTerrain.RIDE_STEP;

    private static final double NOSE = WormEntity.NOSE;
    /** The length of one ring. */
    private static final double RING = 0.24;
    /** How much of the back stands clear of the sand. */
    private static final double SHOWING = 0.2;
    /** The body is out of sight once it is this far past the place where it goes under. */
    private static final double BURIED = 1.3;
    /** How much further it rises to charge. Only the bottom quarter of the mouth stays under the sand. */
    private static final double REAR = 0.55;
    /** How far back along the body it rises, so that what follows the mouth is as big as the mouth. */
    private static final double RISEN = 5;
    /** The mouth's size next to the end of the body. Its lip is then exactly as wide as the widest plates. */
    private static final double MOUTH = 0.905;
    private static final int BODY_SIDES = 14;
    private static final double BODY_ARC = Math.toRadians(80);
    /** A raised head shows more of its flanks. */
    private static final int RAISED_SIDES = 22;
    private static final double RAISED_ARC = Math.toRadians(135);
    static final int HIDE = 0xFFA9A6C6;
    static final int RIM = 0xFFFFF4E2;
    static final int GAP = 0xFF4A4658;

    WormRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(WormEntity worm) {
        return PLATES;
    }

    /** One place along the path, with the direction across it. */
    private record Row(Vec3 centre, Vec3 side, double along) {
        Vec3 at(double across, double width) {
            return centre.add(side.scale(across * width));
        }
    }

    @Override
    public void render(WormEntity worm, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        double width = worm.age().width;
        double time = worm.tickCount + partialTick;
        Vec3 origin = worm.getPosition(partialTick);
        float breach = worm.breach(partialTick);
        if (breach >= 0) {
            drawBreach(worm, origin, Mth.rotLerp(partialTick, worm.yRotO, worm.getYRot()), breach, width, time, pose, buffers);
            return;
        }
        double travel = worm.diveTravel(partialTick);
        float opening = (float) smooth(worm.opening(partialTick));
        double risen = smooth(worm.risen(partialTick));
        double exit = worm.surfaceTravel(partialTick) - NOSE;
        List<Row> rows = rows(worm, origin, partialTick, width);
        drawBody(worm.level(), rows, origin, width, travel, exit, opening, risen, time, pose, buffers);
        super.render(worm, yaw, partialTick, pose, buffers, light);
    }

    /** Places from ahead of the worm back along the path it took. */
    private static List<Row> rows(WormEntity worm, Vec3 origin, float partialTick, double width) {
        double yaw = Mth.rotLerp(partialTick, worm.yRotO, worm.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        List<Row> rows = new ArrayList<>();
        for (int i = (int) Math.round(AHEAD / AHEAD_STEP); i >= 0; i--) {
            rows.add(new Row(origin.add(ahead.scale(i * AHEAD_STEP * width)), sideOf(ahead), -i * AHEAD_STEP));
        }
        Vec3 last = origin;
        double along = 0;
        for (Vec3 point : worm.path) {
            Vec3 way = last.subtract(point).multiply(1, 0, 1);
            double length = way.length();
            // Skips the newest point while the worm is still on top of it.
            if (length < width * 0.02 || way.dot(ahead) < 0 && along == 0) {
                continue;
            }
            along += length / width;
            rows.add(new Row(point, sideOf(way.scale(1 / length)), along));
            last = point;
        }
        return rows;
    }

    private static Vec3 sideOf(Vec3 direction) {
        return new Vec3(-direction.z, 0, direction.x);
    }

    private static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /**
     * The long back of the worm, riding just clear of the sand from nose to tail. Overlapping rings of plates run its
     * whole length, each sliding against the next, with a double row of blunt fins along the spine.
     */
    private static void drawBody(Level level, List<Row> rows, Vec3 origin, double width, double travel, double exit, float opening, double risen, double time,
                                 PoseStack poses, MultiBufferSource buffers) {
        PoseStack.Pose pose = poses.last();
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(PLATES));
        double[] heights = spine(level, rows, width);
        int sides = risen > 0 ? RAISED_SIDES : BODY_SIDES;
        double arc = risen > 0 ? RAISED_ARC : BODY_ARC;
        int rings = (int) ((WormEntity.BODY_LENGTH + NOSE) / RING);
        for (int ring = 0; ring < rings; ring++) {
            double front = -NOSE + ring * RING;
            if (travel - front - RING - NOSE > BURIED || front - travel - exit > BURIED) {
                continue;
            }
            // Each ring starts wide and narrows towards the lip of the next one, so they overlap like scales.
            double[] along = {front, front, front + RING * 0.22, front + RING};
            double[] flare = {0.93, 1.05, 1.06, 0.95};
            int[] colors = {GAP, RIM, HIDE, HIDE};
            Hoop[] hoops = new Hoop[along.length];
            for (int i = 0; i < hoops.length; i++) {
                hoops[i] = hoop(rows, heights, along[i], travel, exit, flare[i], width, opening, risen);
            }
            int light = lightAt(level, hoops[0].centre, width);
            float slide = (float) ((ring % 2 == 0 ? time : -time) * width * 0.003);
            for (int i = 0; i + 1 < hoops.length; i++) {
                for (int side = 0; side < sides; side++) {
                    bodyVertex(buffer, pose, origin, hoops[i], angle(side, sides, arc), slide, along[i] * width, colors[i], light);
                    bodyVertex(buffer, pose, origin, hoops[i], angle(side + 1, sides, arc), slide, along[i] * width, colors[i], light);
                    bodyVertex(buffer, pose, origin, hoops[i + 1], angle(side + 1, sides, arc), slide, along[i + 1] * width, colors[i + 1], light);
                    bodyVertex(buffer, pose, origin, hoops[i + 1], angle(side, sides, arc), slide, along[i + 1] * width, colors[i + 1], light);
                }
            }
            if (ring > 2) {
                // The fins alternate from one side of the spine to the other.
                fin(buffer, pose, origin, hoops[2], ring % 2 == 0 ? 0.2 : -0.2, width, light);
            }
        }
        if (opening > 0.05 && travel < BURIED) {
            Hoop front = hoop(rows, heights, -NOSE, travel, exit, 1, width, opening, risen);
            drawOpenMouth(front, front.up.cross(front.side), origin, time, poses, buffer, lightAt(level, front.centre, width));
        }
    }

    /** The worm threading itself over an arch and back into the sand. See {@link WormBreach}. */
    private static void drawBreach(WormEntity worm, Vec3 origin, float yaw, float time, double width, double age, PoseStack poses, MultiBufferSource buffers) {
        WormBreach shape = WormBreach.of(worm.age());
        if (time >= shape.gone()) {
            return;
        }
        Vec3 ahead = new Vec3(-Math.sin(yaw * Mth.DEG_TO_RAD), 0, Math.cos(yaw * Mth.DEG_TO_RAD));
        PoseStack.Pose pose = poses.last();
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(PLATES));
        int light = lightAt(worm.level(), origin, width);
        double head = shape.head(time);
        double[] back = {0, 0, RING * 0.22, RING};
        double[] flare = {0.93, 1.05, 1.06, 0.95};
        int[] colors = {GAP, RIM, HIDE, HIDE};
        // Only what is between the two feet.
        int first = Math.max(0, (int) ((head - shape.length() - WormBreach.ROOT) / RING));
        int last = (int) (shape.body() / RING);
        for (int ring = first; ring < last && head - ring * RING > -WormBreach.ROOT; ring++) {
            double place = head - ring * RING;
            Hoop[] hoops = new Hoop[back.length];
            for (int i = 0; i < hoops.length; i++) {
                hoops[i] = upright(shape, origin, ahead, place - back[i], width, flare[i] * tail(shape, ring * RING + back[i]));
            }
            float slide = (float) ((ring % 2 == 0 ? age : -age) * width * 0.003);
            for (int i = 0; i + 1 < hoops.length; i++) {
                double near = (ring * RING + back[i]) * width;
                double far = (ring * RING + back[i + 1]) * width;
                for (int side = 0; side < RAISED_SIDES; side++) {
                    bodyVertex(buffer, pose, origin, hoops[i], angle(side, RAISED_SIDES, Math.PI), slide, near, colors[i], light);
                    bodyVertex(buffer, pose, origin, hoops[i], angle(side + 1, RAISED_SIDES, Math.PI), slide, near, colors[i], light);
                    bodyVertex(buffer, pose, origin, hoops[i + 1], angle(side + 1, RAISED_SIDES, Math.PI), slide, far, colors[i + 1], light);
                    bodyVertex(buffer, pose, origin, hoops[i + 1], angle(side, RAISED_SIDES, Math.PI), slide, far, colors[i + 1], light);
                }
            }
            if (ring > 2) {
                // The same two rows of fins as on its back while it travels.
                double angle = ring % 2 == 0 ? 0.2 : -0.2;
                Vec3 left = hoops[2].at(angle - 0.11).subtract(origin);
                Vec3 right = hoops[2].at(angle + 0.11).subtract(origin);
                Vec3 tip = hoops[2].out(angle).scale(width * 0.075);
                Vec3 along = hoops[3].at(angle).subtract(hoops[2].at(angle)).normalize().scale(width * 0.07);
                quad(buffer, pose, left.subtract(along), right.subtract(along), right.add(tip), left.add(tip), light, hoops[2].out(angle));
                quad(buffer, pose, left.add(tip), right.add(tip), right.add(along), left.add(along), light, hoops[2].out(angle));
            }
        }
        if (head < shape.length() + WormBreach.ROOT) {
            Hoop front = upright(shape, origin, ahead, head, width, 1);
            drawOpenMouth(front, front.up.cross(front.side), origin, age, poses, buffer, light);
        }
    }

    /** How thick the body is at a distance behind the head. It tapers off towards the tail. */
    private static double slimness(double along) {
        double end = WormEntity.BODY_LENGTH;
        double tail = Mth.clamp((end - along) / (end * 0.6), 0, 1);
        return 0.15 + 0.85 * Math.sin(tail * Math.PI / 2);
    }

    /** How thick it is at a distance behind the head. The tail is blunt, not a whip. */
    private static double tail(WormBreach shape, double along) {
        return Math.pow(Math.sin(Mth.clamp((shape.body() - along) / 3, 0.002, 1) * Math.PI / 2), 0.7);
    }

    /** A cross-section of the body while it stands up. Its back is on the far side from its prey. */
    private static Hoop upright(WormBreach shape, Vec3 origin, Vec3 ahead, double along, double width, double flare) {
        Vec3 spot = shape.spot(along).scale(width);
        Vec3 points = shape.direction(along);
        Vec3 centre = origin.add(ahead.scale(spot.x)).add(0, spot.y, 0);
        Vec3 up = ahead.scale(-points.y).add(0, points.x, 0);
        return new Hoop(centre, sideOf(ahead), width * 0.5 * flare, up);
    }

    /** A cross-section of the body. */
    private record Hoop(Vec3 centre, Vec3 side, double radius, Vec3 up) {
        Hoop(Vec3 centre, Vec3 side, double radius) {
            this(centre, side, radius, new Vec3(0, 1, 0));
        }

        Vec3 out(double angle) {
            return side.scale(Math.sin(angle)).add(up.scale(Math.cos(angle)));
        }

        Vec3 at(double angle) {
            return centre.add(out(angle).scale(radius));
        }
    }

    /**
     * @param along  the place on the body, measured back from the worm's position before any dive
     * @param travel how far the body has moved forward since the dive began
     * @param exit   where along the path the body comes out of the ground
     */
    private static Hoop hoop(List<Row> rows, double[] heights, double along, double travel, double exit, double flare, double width, float opening, double risen) {
        double place = along - travel;
        int next = rowAfter(rows, place);
        Row a = rows.get(next - 1);
        Row b = rows.get(next);
        double part = Mth.clamp((place - a.along) / Math.max(1e-6, b.along - a.along), 0, 1);
        // The rounded nose opens into a full-width mouth.
        double nose = Mth.lerp(opening, Mth.clamp((along + NOSE) / 0.7, 0, 1), 1);
        double girth = Math.sqrt(1 - Mth.square(1 - nose)) * slimness(along);
        double radius = width * 0.5 * girth;
        double ground = Mth.lerp(part, heights[next - 1], heights[next]);
        // Every part of the body bends at the same two spots: up where the nose came out, and down where it goes under.
        ground = bend(ground, heights[rowAfter(rows, exit)], place - exit, width);
        if (travel > 0) {
            ground = bend(ground, heights[rowAfter(rows, -NOSE)], -place - NOSE, width);
        }
        double top = ground + width * (SHOWING * girth + REAR * risen * smooth((RISEN - along) / RISEN));
        Vec3 centre = a.centre.lerp(b.centre, part);
        return new Hoop(new Vec3(centre.x, top - radius, centre.z), a.side.lerp(b.side, part).normalize(), radius * flare);
    }

    /** Lowers the body once it is past the spot where it meets the ground. */
    private static double bend(double ground, double groundAtSpot, double past, double width) {
        return past <= 0 ? ground : Math.min(ground, groundAtSpot) - 0.6 * past * past * width;
    }

    private static int rowAfter(List<Row> rows, double along) {
        int next = 1;
        while (next < rows.size() - 1 && rows.get(next).along < along) {
            next++;
        }
        return next;
    }

    /** The height of the body along the path. */
    private static double[] spine(Level level, List<Row> rows, double width) {
        double[] ground = new double[rows.size()];
        for (int i = 0; i < ground.length; i++) {
            ground[i] = WormTerrain.groundAcross(level, rows.get(i).centre, rows.get(i).side, width);
        }
        return WormTerrain.ride(ground);
    }

    private static double angle(int side, int sides, double arc) {
        return (2.0 * side / sides - 1) * arc;
    }

    /** The open mouth on the front of the body, facing the way the worm does. */
    private static void drawOpenMouth(Hoop front, Vec3 facing, Vec3 origin, double time, PoseStack poses, VertexConsumer buffer, int light) {
        float r = (float) (front.radius * MOUTH);
        Vec3 centre = front.centre.subtract(origin);
        poses.pushPose();
        poses.translate(centre.x, centre.y, centre.z);
        poses.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) facing.x, (float) facing.y, (float) facing.z));
        SinkholeRenderer.drawLip(r, false, poses.last(), buffer, light);
        SinkholeRenderer.drawThroat(r, r * 1.9F, -r * 1.9F, time, poses, buffer, light);
        poses.popPose();
    }

    private static void bodyVertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 origin, Hoop hoop, double angle, float slide,
                                   double along, int color, int light) {
        vertex(buffer, pose, hoop.at(angle).subtract(origin), (float) (angle * hoop.radius) + slide, (float) along,
                color, light, hoop.out(angle));
    }

    private static void fin(VertexConsumer buffer, PoseStack.Pose pose, Vec3 origin, Hoop hoop, double angle, double width, int light) {
        double size = hoop.radius * 2 / width;
        Vec3 left = hoop.at(angle - 0.11).subtract(origin);
        Vec3 right = hoop.at(angle + 0.11).subtract(origin);
        Vec3 ahead = new Vec3(hoop.side.z, 0, -hoop.side.x).scale(width * 0.07 * size);
        double base = Math.min(left.y, right.y);
        plate(buffer, pose, left, right, ahead, base - width * 0.03, base + width * 0.075 * size, light);
    }

    /** A wedge that leans back: a sloped face in front and a steep one behind. */
    private static void plate(VertexConsumer buffer, PoseStack.Pose pose, Vec3 left, Vec3 right, Vec3 ahead,
                              double bottom, double top, int light) {
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 frontLeft = left.add(ahead);
        Vec3 frontRight = right.add(ahead);
        Vec3 backLeft = left.subtract(ahead);
        Vec3 backRight = right.subtract(ahead);
        quad(buffer, pose, at(frontLeft, bottom), at(frontRight, bottom), at(right, top), at(left, top), light, up.add(ahead).normalize());
        quad(buffer, pose, at(left, top), at(right, top), at(backRight, top), at(backLeft, top), light, up);
        quad(buffer, pose, at(backLeft, top), at(backRight, top), at(backRight, bottom), at(backLeft, bottom), light, ahead.normalize().reverse());
        Vec3 side = right.subtract(left).multiply(1, 0, 1).normalize();
        quad(buffer, pose, at(frontLeft, bottom), at(left, top), at(backLeft, top), at(backLeft, bottom), light, side.reverse());
        quad(buffer, pose, at(frontRight, bottom), at(right, top), at(backRight, top), at(backRight, bottom), light, side);
    }

    private static Vec3 at(Vec3 place, double y) {
        return new Vec3(place.x, y, place.z);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int light, Vec3 normal) {
        float across = (float) a.distanceTo(b);
        float along = (float) b.distanceTo(c);
        vertex(buffer, pose, a, 0, along, HIDE, light, normal);
        vertex(buffer, pose, b, across, along, HIDE, light, normal);
        vertex(buffer, pose, c, across, 0, HIDE, light, normal);
        vertex(buffer, pose, d, 0, 0, HIDE, light, normal);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int color, int light, Vec3 normal) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static int lightAt(Level level, Vec3 centre, double width) {
        int y = WormTerrain.height(level, centre.x, centre.z) + Mth.ceil(width * 0.4);
        return LevelRenderer.getLightColor(level, BlockPos.containing(centre.x, y, centre.z));
    }
}
