package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Development only: ./gradlew runPhotos (or runPhotos -Pphotos=dive) makes a fresh world, photographs each age of worm, then quits. */
@EventBusSubscriber(modid = Arrakis.MOD_ID, value = Dist.CLIENT)
public final class WormPhotographer {
    private static final String MODE = System.getProperty("arrakis.photos", "");
    private static final boolean ENABLED = !MODE.isEmpty();
    /** Photographs one adult coming up and going under, instead of each age travelling. */
    private static final boolean DIVE = MODE.equals("dive");
    private static final int[] DIVE_SHOTS = {25, 80, 130, 175};
    private static final int SETTLE = 200;
    private static final int PER_AGE = DIVE ? 400 : 230;
    /** Time for the terrain around the new camera spot to load and draw. */
    private static final int CAMERA_SETTLE = 70;

    private static boolean creating;
    private static int ticks;
    private static Vec3 scene;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED) {
            return;
        }
        if (minecraft.level == null || minecraft.player == null) {
            if (!creating && minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
                creating = true;
                createWorld(minecraft);
            }
            return;
        }
        ticks++;
        var server = minecraft.getSingleplayerServer();
        minecraft.options.hideGui = true;
        if (ticks == 20) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                level.setDayTime(3000);
                scene = findDunes(level);
                server.getPlayerList().getPlayers().getFirst().teleportTo(scene.x, 140, scene.z);
            });
        }
        if (scene == null || ticks < SETTLE) {
            return;
        }
        int step = ticks - SETTLE;
        if (step / PER_AGE >= (DIVE ? 1 : WormAge.values().length)) {
            minecraft.stop();
            return;
        }
        WormAge age = DIVE ? WormAge.ADULT : WormAge.values()[step / PER_AGE];
        int time = step % PER_AGE;
        // The worm travels along x past the scene, with the camera off to one side.
        double run = age.width * 2.5 + 20;
        if (time == CAMERA_SETTLE) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                level.getEntities(ArrakisEntities.WORM.get(), worm -> true).forEach(WormEntity::discard);
                WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
                worm.setAge(age);
                double x = scene.x - run;
                worm.setPos(x, WormTerrain.height(level, x, scene.z), scene.z);
                worm.headFor(scene.add(150, 0, 0));
                level.addFreshEntity(worm);
            });
        }
        minecraft.player.getAbilities().flying = true;
        if (time == 0) {
            // Moved by the server, so that it sends the right chunks.
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                double height = WormTerrain.height(server.overworld(), scene.x, scene.z);
                player.teleportTo(scene.x + age.width * 0.8, height + age.width * 1.3 + 3, scene.z + age.width * 2.6 + 4);
            });
        }
        minecraft.player.setDeltaMovement(Vec3.ZERO);
        minecraft.level.entitiesForRendering().forEach(entity -> {
            if (entity instanceof WormEntity worm) {
                minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, worm.position().add(-age.width * 1.5, 0, 0));
            }
        });
        if (DIVE) {
            int diving = time - CAMERA_SETTLE - 130;
            if (diving == 0) {
                server.execute(() -> server.overworld().getEntities(ArrakisEntities.WORM.get(), worm -> true).forEach(WormEntity::kill));
            }
            for (int shot : new int[] {-115, -80, -20}) {
                if (diving == shot) {
                    Screenshot.grab(minecraft.gameDirectory, "rise_" + (130 + shot) + ".png", minecraft.getMainRenderTarget(), message -> {});
                }
            }
            for (int shot : DIVE_SHOTS) {
                if (diving == shot) {
                    Screenshot.grab(minecraft.gameDirectory, "dive_" + shot + ".png", minecraft.getMainRenderTarget(), message -> {});
                }
            }
        } else if (time == CAMERA_SETTLE + 150) {
            Screenshot.grab(minecraft.gameDirectory, age.getSerializedName() + ".png",
                    minecraft.getMainRenderTarget(), message -> {});
        }
    }

    private static void createWorld(Minecraft minecraft) {
        var settings = new LevelSettings("photos", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel("photos-" + System.currentTimeMillis(), settings,
                new WorldOptions(7, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(ResourceKey.create(Registries.WORLD_PRESET, Arrakis.id("arrakis"))).createWorldDimensions(),
                minecraft.screen);
    }

    /** The middle of a wide stretch without rock. */
    private static Vec3 findDunes(ServerLevel level) {
        DensityFunction rock = level.getChunkSource().randomState().router().continents();
        for (int radius = 0; radius < 8000; radius += 100) {
            for (int angle = 0; angle < 16; angle++) {
                int x = (int) (Math.cos(angle * Math.PI / 8) * radius);
                int z = (int) (Math.sin(angle * Math.PI / 8) * radius);
                boolean open = true;
                for (int dx = -200; dx <= 200 && open; dx += 25) {
                    for (int dz = -75; dz <= 75 && open; dz += 25) {
                        open = rock.compute(new DensityFunction.SinglePointContext(x + dx, 0, z + dz)) < 0.17;
                    }
                }
                if (open) {
                    return new Vec3(x, 0, z);
                }
            }
        }
        throw new IllegalStateException("No open dunes found");
    }
}
