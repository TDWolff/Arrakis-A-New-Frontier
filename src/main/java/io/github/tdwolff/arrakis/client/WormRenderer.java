package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.tdwolff.arrakis.Arrakis;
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
 * Draws a travelling worm as a V-shaped wave of sand laid over the real dunes. No blocks change.
 * Distances along and across the wave are measured in worm widths.
 */
final class WormRenderer extends EntityRenderer<WormEntity> {
    private static final ResourceLocation SAND = Arrakis.id("textures/block/dune_sand.png");
    private static final ResourceLocation PLATES = Arrakis.id("textures/block/dark_desert_rock.png");

    private static final int COLUMNS = 40;
    /** How far the bow wave reaches ahead of the worm. */
    private static final double BOW = 0.9;
    private static final double BOW_STEP = 0.1;
    /** The outer edge of the wave sits this far under the ground, so it blends into the dune. */
    private static final double SUNK = 0.4;
    private static final double STEP = 0.7;

    private static final double NOSE = WormEntity.NOSE;
    /** The length of one ring. */
    private static final double RING = 0.24;
    /** How much of the back stands clear of the sand. */
    private static final double SHOWING = 0.2;
    /** The body is out of sight once it is this far past the place where it goes under. */
    private static final double BURIED = 1.3;
    /** How much further the head lifts to charge. */
    private static final double REAR = 0.42;
    private static final int STIFFNESS = 7;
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
        return SAND;
    }

    /** One line of points across the wave. */
    private record Row(Vec3 centre, Vec3 side, double along) {
        Vec3 at(double across, double width) {
            return centre.add(side.scale(across * width));
        }

        double halfWidth() {
            return 0.85 + 0.5 * Mth.clamp(along, 0, WormEntity.WAKE_LENGTH);
        }
    }

    @Override
    public void render(WormEntity worm, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float strength = worm.strength(partialTick);
        if (strength <= 0) {
            return;
        }
        double width = worm.age().width;
        double time = worm.tickCount + partialTick;
        Vec3 origin = worm.getPosition(partialTick);
        double travel = worm.diveTravel(partialTick);
        float opening = (float) smooth(worm.opening(partialTick));
        double exit = worm.surfaceTravel(partialTick) - NOSE;
        List<Row> rows = rows(worm, origin, partialTick, width);
        drawSand(worm, rows, origin, width, strength, travel, exit, opening, time, pose.last(), buffers);
        drawBody(worm.level(), rows, origin, width, travel, exit, opening, time, pose, buffers);
        super.render(worm, yaw, partialTick, pose, buffers, light);
    }

    /** Lines across the wave from the bow back along the path the worm took. */
    private static List<Row> rows(WormEntity worm, Vec3 origin, float partialTick, double width) {
        double yaw = Mth.rotLerp(partialTick, worm.yRotO, worm.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        List<Row> rows = new ArrayList<>();
        double reach = BOW + (worm.isDiving() ? worm.sandAhead() + 0.5 : 0);
        for (int i = (int) Math.round(reach / BOW_STEP); i >= 0; i--) {
            rows.add(new Row(origin.add(ahead.scale(i * BOW_STEP * width)), sideOf(ahead), -i * BOW_STEP));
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

    /** Height of the wave in worm widths. */
    private static double wave(double along, double across, double time, float opening) {
        double fade = Mth.clamp(1 - along / WormEntity.WAKE_LENGTH, 0, 1);
        // The bow wave is pushed up ahead of the nose, and the back follows it out of the sand.
        // An open mouth scoops that wave up instead of pushing it.
        double crest = 0.24 * (1 - 0.85 * opening) * Math.exp(-Mth.square((along + 0.4) / 0.35) - Mth.square(across / 0.42));
        double arm = 0.36 + 0.5 * along;
        double arms = along < -0.4 ? 0 : 0.17 * fade * Math.min(1, (along + 0.4) / 0.5)
                * Math.exp(-Mth.square((Math.abs(across) - arm) / 0.15));
        double height = Math.max(crest, arms);
        double boil = Math.sin(across * 31 + time * 0.55) * Math.sin(along * 27 - time * 0.7);
        return height * (1 + 0.14 * boil);
    }

    /** How far the wave stands above the ground, in blocks. Small waves get enough extra to clear a dune's steps. */
    private static double lift(double along, double across, double time, double width, float strength, float opening) {
        double wave = wave(along, across, time, opening);
        return (wave * width + STEP * Math.min(1, wave * 10)) * strength - SUNK;
    }

    private static void drawSand(WormEntity worm, List<Row> rows, Vec3 origin, double width, float strength, double travel, double exit, float opening, double time,
                                 PoseStack.Pose pose, MultiBufferSource buffers) {
        Level level = worm.level();
        // As the worm goes under, its wave rolls on ahead and settles. A mound churns where the body follows it down.
        double drift = Math.min(travel, worm.sandAhead());
        float rolling = strength * (float) (1 - smooth(travel / 2));
        double mound = worm.isDiving() ? 0.16 * smooth(travel) * (1 - smooth(travel - WormEntity.BODY_LENGTH)) : 0;
        // The same happens where the rest of the body is still sliding out.
        double exitMound = 0.14 * smooth((exit + NOSE) * 3) * (1 - smooth(exit + travel - WormEntity.BODY_LENGTH));
        Vec3[][] points = new Vec3[rows.size()][COLUMNS + 1];
        int[] lights = new int[rows.size()];
        for (int r = 0; r < rows.size(); r++) {
            Row row = rows.get(r);
            lights[r] = lightAt(level, row.centre, width);
            for (int c = 0; c <= COLUMNS; c++) {
                double across = (2.0 * c / COLUMNS - 1) * row.halfWidth();
                Vec3 at = row.at(across, width);
                double lift = lift(row.along + drift, across, time, width, rolling, opening);
                double churn = Math.max(mound * Math.exp(-Mth.square((row.along + 0.85) / 0.35) - Mth.square(across / 0.5)),
                        exitMound * Math.exp(-Mth.square((row.along - exit - 0.4) / 0.35) - Mth.square(across / 0.5)));
                lift = Math.max(lift, churn * (1 + 0.2 * Math.sin(across * 23 + time * 0.6)) * width * strength - SUNK);
                points[r][c] = new Vec3(at.x, ground(level, at.x, at.z) + lift, at.z);
            }
        }

        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(SAND));
        // The texture repeats every block, so only the fraction matters.
        double u0 = Mth.floor(origin.x);
        double v0 = Mth.floor(origin.z);
        int[][] corners = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int r = 0; r + 1 < rows.size() && rows.get(r).along < Math.max(WormEntity.WAKE_LENGTH, exit + 1.2); r++) {
            for (int c = 0; c < COLUMNS; c++) {
                for (int[] corner : corners) {
                    int row = r + corner[0];
                    int column = c + corner[1];
                    Vec3 point = points[row][column];
                    Vec3 normal = normal(points, row, column);
                    vertex(buffer, pose, point.subtract(origin), (float) (point.x - u0), (float) (point.z - v0),
                            shade(normal), lights[row], normal);
                }
            }
        }
    }

    private static double smooth(double value) {
        double x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Matches the brightness of the dunes on flat ground, and darkens slopes, more so on the side away from the light. */
    private static int shade(Vec3 normal) {
        double shade = 0.92 - 0.55 * (1 - normal.y) - 0.18 * Math.max(0, -normal.x);
        int value = (int) (255 * Mth.clamp(shade, 0.4, 1));
        return 0xFF000000 | value << 16 | value << 8 | value;
    }

    private static Vec3 normal(Vec3[][] points, int row, int column) {
        Vec3 along = points[Math.min(row + 1, points.length - 1)][column].subtract(points[Math.max(row - 1, 0)][column]);
        Vec3 across = points[row][Math.min(column + 1, COLUMNS)].subtract(points[row][Math.max(column - 1, 0)]);
        Vec3 normal = along.cross(across).normalize();
        return normal.y < 0 ? normal.reverse() : normal;
    }

    /**
     * The long back of the worm, riding just clear of the sand from nose to tail. Overlapping rings of plates run its
     * whole length, each sliding against the next, with a double row of blunt fins along the spine.
     */
    private static void drawBody(Level level, List<Row> rows, Vec3 origin, double width, double travel, double exit, float opening, double time,
                                 PoseStack poses, MultiBufferSource buffers) {
        PoseStack.Pose pose = poses.last();
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(PLATES));
        double[] heights = spine(level, rows, width);
        int sides = opening > 0 ? RAISED_SIDES : BODY_SIDES;
        double arc = opening > 0 ? RAISED_ARC : BODY_ARC;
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
                hoops[i] = hoop(rows, heights, along[i], travel, exit, flare[i], width, opening);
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
            Hoop front = hoop(rows, heights, -NOSE, travel, exit, 1, width, opening);
            drawOpenMouth(front, origin, time, poses, buffer, lightAt(level, front.centre, width));
        }
    }

    /** A cross-section of the body. */
    private record Hoop(Vec3 centre, Vec3 side, double radius) {
        Vec3 out(double angle) {
            return side.scale(Math.sin(angle)).add(0, Math.cos(angle), 0);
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
    private static Hoop hoop(List<Row> rows, double[] heights, double along, double travel, double exit, double flare, double width, float opening) {
        double end = WormEntity.BODY_LENGTH;
        double place = along - travel;
        int next = rowAfter(rows, place);
        Row a = rows.get(next - 1);
        Row b = rows.get(next);
        double part = Mth.clamp((place - a.along) / Math.max(1e-6, b.along - a.along), 0, 1);
        // The rounded nose opens into a full-width mouth.
        double nose = Mth.lerp(opening, Mth.clamp((along + NOSE) / 0.7, 0, 1), 1);
        double tail = Mth.clamp((end - along) / (end * 0.6), 0, 1);
        double girth = Math.sqrt(1 - Mth.square(1 - nose)) * (0.15 + 0.85 * Math.sin(tail * Math.PI / 2));
        double radius = width * 0.5 * girth;
        double ground = Mth.lerp(part, heights[next - 1], heights[next]);
        // Every part of the body bends at the same two spots: up where the nose came out, and down where it goes under.
        ground = bend(ground, heights[rowAfter(rows, exit)], place - exit, width);
        if (travel > 0) {
            ground = bend(ground, heights[rowAfter(rows, -NOSE)], -place - NOSE, width);
        }
        double top = ground + width * (SHOWING * girth + REAR * opening * smooth((1.6 - along) / 1.6));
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

    /** Ground heights along the path, averaged so the stiff body bridges small dips instead of bending into them. */
    private static double[] spine(Level level, List<Row> rows, double width) {
        double[] ground = new double[rows.size()];
        for (int i = 0; i < ground.length; i++) {
            Row row = rows.get(i);
            for (int j = -1; j <= 1; j++) {
                Vec3 at = row.at(j * 0.25, width);
                ground[i] += ground(level, at.x, at.z) / 3;
            }
        }
        double[] smooth = new double[ground.length];
        for (int i = 0; i < ground.length; i++) {
            double total = 0;
            double weights = 0;
            for (int j = Math.max(0, i - STIFFNESS); j <= Math.min(ground.length - 1, i + STIFFNESS); j++) {
                double weight = STIFFNESS + 1 - Math.abs(i - j);
                total += ground[j] * weight;
                weights += weight;
            }
            smooth[i] = total / weights;
        }
        return smooth;
    }

    private static double angle(int side, int sides, double arc) {
        return (2.0 * side / sides - 1) * arc;
    }

    /** The open mouth on the front of the body, facing the way the worm charges. */
    private static void drawOpenMouth(Hoop front, Vec3 origin, double time, PoseStack poses, VertexConsumer buffer, int light) {
        float r = (float) (front.radius * 0.93);
        Vec3 centre = front.centre.subtract(origin);
        poses.pushPose();
        poses.translate(centre.x, centre.y, centre.z);
        poses.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) front.side.z, 0, (float) -front.side.x));
        SinkholeRenderer.drawLip(r, poses.last(), buffer, light);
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

    /** The height of the ground, smoothed between block centres. */
    private static double ground(Level level, double x, double z) {
        int x0 = Mth.floor(x - 0.5);
        int z0 = Mth.floor(z - 0.5);
        return Mth.lerp2(x - 0.5 - x0, z - 0.5 - z0,
                WormTerrain.height(level, x0, z0), WormTerrain.height(level, x0 + 1, z0),
                WormTerrain.height(level, x0, z0 + 1), WormTerrain.height(level, x0 + 1, z0 + 1));
    }
}
