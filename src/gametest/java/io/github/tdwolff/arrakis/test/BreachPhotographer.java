package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormBreach;
import io.github.tdwolff.arrakis.worm.WormEntity;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Development only: ./gradlew runPhotos -Pphotos=breach shows every age breaching and charging, from several sides. */
final class BreachPhotographer {
    private static final int SETTLE = 160;
    /** The camera stands still for this long before a picture, so that the land behind it is drawn. */
    private static final int STILL = 2;

    private enum View { SIDE, FRONT, BACK, PLAYER }

    private record Shot(int time, String moment, View view) {}

    private static int age;
    private static int waited;
    private static int charged;
    private static int stood;
    private static Shot aimed;
    private static boolean sent;
    private static Vec3 foot;
    private static Vec3 prey;
    private static List<Shot> breaching;
    private static List<Shot> charging;

    private BreachPhotographer() {}

    static void tick(Minecraft minecraft, Vec3 scene) {
        if (age >= WormAge.values().length) {
            minecraft.stop();
            return;
        }
        WormAge now = WormAge.values()[age];
        minecraft.player.getAbilities().flying = true;
        minecraft.player.setDeltaMovement(Vec3.ZERO);
        if (waited++ == 0) {
            minecraft.options.renderDistance().set(16);
            plan(now);
            double ground = WormTerrain.height(minecraft.level, scene.x, scene.z);
            foot = new Vec3(scene.x - 60, ground, scene.z);
            prey = foot.add(now == WormAge.GRANDFATHER ? 150 : 100, 0, 0);
        }
        WormEntity worm = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof WormEntity found) {
                worm = found;
            }
        }
        if (waited < SETTLE) {
            aim(minecraft, View.SIDE, foot, now, false);
            return;
        }
        if (!sent) {
            sent = true;
            send(minecraft, now);
            return;
        }
        if (worm == null) {
            if (waited > SETTLE + 60) {
                Arrakis.LOGGER.info("PHOTO {} is gone, with {} and {} pictures left", now, breaching.size(), charging.size());
                age++;
                waited = charged = 0;
                sent = false;
            }
            return;
        }
        float breach = worm.breach(0);
        charged = worm.isCharging() && !worm.isDiving() ? charged + 1 : 0;
        boolean late = breaching.isEmpty() || breach < 0 && worm.tickCount > 40;
        List<Shot> shots = late ? charging : breaching;
        if (shots.isEmpty()) {
            return;
        }
        Shot next = shots.getFirst();
        int time = late ? charged : (int) breach;
        stood = next == aimed ? stood + 1 : 0;
        aimed = next;
        if (stood > STILL && time >= next.time) {
            Screenshot.grab(minecraft.gameDirectory, "breach_" + now.getSerializedName() + "_" + next.moment + "_" + next.view.name().toLowerCase() + ".png",
                    minecraft.getMainRenderTarget(), message -> {});
            shots.removeFirst();
            if (shots.isEmpty()) {
                return;
            }
            next = shots.getFirst();
            aimed = next;
            stood = 0;
        }
        aim(minecraft, next.view, late ? worm.position() : foot, now, late);
    }

    private static void plan(WormAge now) {
        WormBreach shape = WormBreach.of(now);
        int pours = shape.gone() - shape.lands();
        int falls = shape.lands() - shape.topples();
        breaching = new ArrayList<>();
        moment(breaching, shape.rise() / 3, "1_up", View.SIDE);
        moment(breaching, shape.rise() + 4, "2_look", View.SIDE, View.FRONT, View.BACK, View.PLAYER);
        moment(breaching, shape.topples() + falls * 6 / 10, "3_over", View.SIDE, View.FRONT);
        moment(breaching, shape.lands() - 4, "4_in", View.SIDE, View.BACK);
        moment(breaching, shape.lands() + pours * 3 / 10, "5_pouring", View.SIDE);
        moment(breaching, shape.lands() + pours * 62 / 100, "6_tail", View.SIDE, View.BACK);
        moment(breaching, shape.lands() + pours * 82 / 100, "6_tail_last", View.SIDE);
        breaching.sort(Comparator.comparingInt(Shot::time));
        charging = new ArrayList<>();
        int pace = now == WormAge.GRANDFATHER ? 3 : 1;
        charging.add(new Shot(6 * pace, "7_charge", View.SIDE));
        charging.add(new Shot(12 * pace, "7_charge", View.FRONT));
        charging.add(new Shot(18 * pace, "7_charge", View.PLAYER));
    }

    private static void moment(List<Shot> shots, int time, String name, View... views) {
        for (int i = 0; i < views.length; i++) {
            shots.add(new Shot(time + i * (STILL + 2), name, views[i]));
        }
    }

    private static void send(Minecraft minecraft, WormAge now) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel level = server.overworld();
            level.getEntities(ArrakisEntities.WORM.get(), worm -> true).forEach(WormEntity::discard);
            WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
            worm.setAge(now);
            worm.setPos(foot.x, WormTerrain.height(level, foot.x, foot.z), foot.z);
            worm.strikeFromBelow(false);
            worm.headFor(prey);
            level.addFreshEntity(worm);
        });
    }

    /** Puts the camera beside the worm. Distances are in worm widths, with the worm heading along x. */
    private static void aim(Minecraft minecraft, View view, Vec3 at, WormAge now, boolean charge) {
        double width = now.width;
        Vec3 from = switch (view) {
            case SIDE -> charge ? at.add(1.2 * width, 0.9 * width + 2, 2.4 * width) : at.add(1.4 * width, 1.5 * width, (now == WormAge.GRANDFATHER ? 2.9 : 3.4) * width);
            case FRONT -> charge ? at.add(3.2 * width, 0.7 * width + 2, 0.9 * width) : at.add((now == WormAge.GRANDFATHER ? 3.4 : 5) * width, 0.9 * width, 1.1 * width);
            case BACK -> at.add(-2.4 * width, 2.2 * width, 2.6 * width);
            case PLAYER -> prey;
        };
        Vec3 look = charge ? at.add(0, 0.25 * width, 0) : at.add(1.3 * width, (view == View.PLAYER ? 1 : 1.3) * width, 0);
        double floor = WormTerrain.height(minecraft.level, from.x, from.z) + 1.7;
        var player = minecraft.player;
        player.setPos(from.x, (view == View.PLAYER ? floor : Math.max(floor, from.y)) - player.getEyeHeight(), from.z);
        player.setOldPosAndRot();
        player.lookAt(EntityAnchorArgument.Anchor.EYES, look);
        player.setOldPosAndRot();
    }
}
