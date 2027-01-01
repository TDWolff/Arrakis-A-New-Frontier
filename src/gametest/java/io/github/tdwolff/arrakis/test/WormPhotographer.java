package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.SinkholeShape;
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
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Development only: ./gradlew runPhotos (or runPhotos -Pphotos=dive) makes a fresh world, photographs each age of worm, then quits. */
@EventBusSubscriber(modid = Arrakis.MOD_ID, value = Dist.CLIENT)
public final class WormPhotographer {
    private static final String MODE = System.getProperty("arrakis.photos", "");
    private static final boolean ENABLED = !MODE.isEmpty();
    /** Photographs one adult coming up and going under, instead of each age travelling. */
    private static final boolean DIVE = MODE.equals("dive");
    /** Photographs an adult's sinkhole at every stage, then a grandfather's, and reports how hard the server worked. */
    private static final boolean SINKHOLE = MODE.equals("sinkhole") || MODE.equals("speed") || MODE.equals("mouth");
    /** Close-ups of every age's mouth, for checking how it sits in the sand. */
    private static final boolean MOUTH = MODE.equals("mouth");
    /** Only the grandfather's sinkhole, without pictures, which would slow the game down themselves. */
    private static final boolean SPEED = MODE.equals("speed");
    /** Drops a survival player with diamonds into an adult's sinkhole and reports what is left of them. */
    private static final boolean SWALLOW = MODE.equals("swallow");
    /** Photographs an adult charging a cow from the side, then charges a survival player and reports what is left. */
    private static final boolean CHARGE = MODE.equals("charge") || MODE.equals("ridge");
    /** The same, with a thin ridge of sand in the way. */
    private static final boolean RIDGE = MODE.equals("ridge");
    /** Photographs the character builder and the mental map. */
    private static final boolean CHARACTER = MODE.equals("character");
    /** Photographs the noise line while a survival player walks, sprints and is heard. */
    private static final boolean NOISE = MODE.equals("noise");
    /** Finds one of each wreck in the new world and photographs it, then the new items. */
    private static final boolean WRECKS = MODE.equals("wrecks");
    /** Stages the pictures for the wiki. With wiki:farm,camp it only takes those whose names start that way. */
    private static final boolean WIKI = MODE.startsWith("wiki");
    private static final int[] DIVE_SHOTS = {25, 80, 130, 175};
    /** Speed only means something once the new world has finished generating around the player. */
    private static final int SETTLE = SPEED ? 800 : 200;
    private static final int PER_AGE = DIVE ? 400 : 230;
    /** Time for the terrain around the new camera spot to load and draw. */
    private static final int CAMERA_SETTLE = 70;

    private static boolean creating;
    private static int ticks;
    private static Vec3 scene;
    private static int chargeTicks;
    private static int gapeTicks;
    private static volatile long worstTick;
    private static long tickStart;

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
        minecraft.options.hideGui = !CHARACTER && !NOISE && !WRECKS;
        if (ticks == 20) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                level.setDayTime(3000);
                scene = findDunes(level);
                if (!CHARACTER) {
                    Characters.choose(server.getPlayerList().getPlayers().getFirst(), Character.DEFAULT);
                }
                server.getPlayerList().getPlayers().getFirst().teleportTo(scene.x, 140, scene.z);
            });
        }
        if (scene == null || ticks < SETTLE) {
            return;
        }
        int step = ticks - SETTLE;
        if (WRECKS) {
            WreckPhotographer.tick(minecraft, step);
            return;
        }
        if (WIKI) {
            WikiPhotographer.tick(minecraft, scene);
            return;
        }
        if (MODE.equals("breach")) {
            BreachPhotographer.tick(minecraft, scene);
            return;
        }
        if (NOISE) {
            photographNoise(minecraft, step);
            return;
        }
        if (CHARACTER) {
            CharacterPhotographer.tick(minecraft, scene, step);
            return;
        }
        if (!SINKHOLE && !SWALLOW && !CHARGE && step / PER_AGE >= (DIVE ? 1 : WormAge.values().length)) {
            minecraft.stop();
            return;
        }
        if (CHARGE) {
            photographCharge(minecraft, step);
            return;
        }
        if (SWALLOW) {
            swallowPlayer(minecraft, step);
            return;
        }
        if (MOUTH) {
            photographMouths(minecraft, step);
            return;
        }
        if (SINKHOLE) {
            photographSinkhole(minecraft, step);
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

    private static void photographNoise(Minecraft minecraft, int step) {
        var server = minecraft.getSingleplayerServer();
        var player = minecraft.player;
        if (step == 0) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                level.setDayTime(3000);
                var one = server.getPlayerList().getPlayers().getFirst();
                one.setGameMode(GameType.SURVIVAL);
                one.teleportTo(scene.x, WormTerrain.height(level, scene.x, scene.z), scene.z);
            });
        }
        player.setYRot(90);
        player.setXRot(8);
        minecraft.options.keyUp.setDown(step > 40);
        minecraft.options.keyJump.setDown(player.horizontalCollision);
        player.setSprinting(step > 130);
        for (int shot : new int[] {110, 250, 330, 420}) {
            if (step == shot) {
                Screenshot.grab(minecraft.gameDirectory, "noise_" + shot + ".png", minecraft.getMainRenderTarget(), message -> {});
                var noise = player.getData(io.github.tdwolff.arrakis.registry.ArrakisAttachments.WORM_NOISE);
                Arrakis.LOGGER.info("NOISE at {}: level {}, loudness {}, heard {}", step, noise.level(), noise.loudness(), noise.heard());
            }
        }
        if (step > 440) {
            minecraft.stop();
        }
    }

    private static void photographCharge(Minecraft minecraft, int step) {
        var server = minecraft.getSingleplayerServer();
        int secondScene = CAMERA_SETTLE + 200;
        boolean onPlayer = step >= secondScene;
        int time = onPlayer ? step - secondScene : step - CAMERA_SETTLE;
        if (step == 0) {
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.teleportTo(scene.x + 6, WormTerrain.height(server.overworld(), scene.x, scene.z) + 11, scene.z + 26);
            });
        }
        if (time == 0) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                var player = server.getPlayerList().getPlayers().getFirst();
                level.getEntities(ArrakisEntities.WORM.get(), worm -> true).forEach(WormEntity::discard);
                Vec3 prey = new Vec3(scene.x, WormTerrain.height(level, scene.x, scene.z), scene.z);
                if (onPlayer) {
                    player.setGameMode(GameType.SURVIVAL);
                    player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
                    player.teleportTo(prey.x, prey.y, prey.z);
                } else {
                    EntityType.COW.spawn(level, net.minecraft.core.BlockPos.containing(prey), MobSpawnType.COMMAND).setNoAi(true);
                }
                if (RIDGE && !onPlayer) {
                    for (int across = -14; across <= 14; across++) {
                        for (int along = -14; along <= -10; along++) {
                            int tall = 12 - Math.abs(along + 12) * 3 - Math.abs(across) / 3;
                            int bottom = WormTerrain.height(level, scene.x + along, scene.z + across);
                            for (int up = 0; up < tall; up++) {
                                level.setBlockAndUpdate(net.minecraft.core.BlockPos.containing(scene.x + along, bottom + up, scene.z + across),
                                        io.github.tdwolff.arrakis.registry.ArrakisBlocks.DUNE_SAND.get().defaultBlockState());
                            }
                        }
                    }
                }
                WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), level);
                worm.setAge(WormAge.ADULT);
                double x = scene.x - 50;
                worm.setPos(x, WormTerrain.height(level, x, scene.z), scene.z);
                worm.strikeFromBelow(false);
                worm.headFor(prey);
                level.addFreshEntity(worm);
            });
        }
        WormEntity worm = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof WormEntity found) {
                worm = found;
            }
        }
        if (worm == null) {
            if (onPlayer && time > 40) {
                minecraft.stop();
            }
            return;
        }
        if (!onPlayer) {
            minecraft.player.setDeltaMovement(Vec3.ZERO);
        }
        minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, worm.position().add(onPlayer ? 0 : -4, 4, 0));
        chargeTicks = worm.isCharging() ? chargeTicks + 1 : 0;
        gapeTicks = worm.isGaping() ? gapeTicks + 1 : 0;
        if (!worm.isCharging() && (gapeTicks == 10 || gapeTicks == 35)) {
            Screenshot.grab(minecraft.gameDirectory, (onPlayer ? "gape_player_" : "gape_") + gapeTicks + ".png",
                    minecraft.getMainRenderTarget(), message -> {});
        }
        for (int shot : onPlayer ? new int[] {20, 27} : RIDGE ? new int[] {5, 10, 15, 22, 34, 50} : new int[] {8, 22, 34, 50}) {
            if (chargeTicks == shot && !worm.isDiving()) {
                Screenshot.grab(minecraft.gameDirectory, (onPlayer ? "charge_player_" : "charge_") + shot + ".png",
                        minecraft.getMainRenderTarget(), message -> {});
            }
        }
        if (onPlayer && time % 5 == 0) {
            double gap = scene.x - worm.getX();
            boolean charging = worm.isCharging();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                Arrakis.LOGGER.info("CHARGE at {}: worm {} blocks away, charging {}, health {}, diamonds {}", time, (int) gap, charging,
                        player.getHealth(), player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND));
            });
        }
    }

    private static void swallowPlayer(Minecraft minecraft, int step) {
        var server = minecraft.getSingleplayerServer();
        SinkholeShape shape = SinkholeShape.of(WormAge.ADULT);
        if (step == 0) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
                player.giveExperienceLevels(10);
                player.teleportTo(scene.x + shape.radius() * 0.6, WormTerrain.height(level, scene.x + shape.radius() * 0.6, scene.z), scene.z);
            });
        }
        if (step == CAMERA_SETTLE) {
            server.execute(() -> SinkholeEntity.open(server.overworld(), new Vec3(scene.x, 0, scene.z), WormAge.ADULT));
        }
        int time = step - CAMERA_SETTLE;
        // Down the slope at first, then up out of the throat.
        minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, time < shape.openAt() ? new Vec3(scene.x, minecraft.player.getY() + 1, scene.z)
                : new Vec3(scene.x + 0.5, minecraft.player.getY() + 14, scene.z + 0.5));
        if (time == shape.openAt() + 10 || time == shape.closeAt() + 7) {
            Screenshot.grab(minecraft.gameDirectory, time < shape.closeAt() ? "swallowed_open.png" : "swallowed_shut.png",
                    minecraft.getMainRenderTarget(), message -> {});
        }
        if (time >= 0 && time % (time > shape.escape() && time < shape.closeAt() ? 2 : 10) == 0 && time <= shape.end()) {
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                int items = server.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(40)).size();
                Arrakis.LOGGER.info("SWALLOW at {}: {} from the middle, y {}, health {}, diamonds {}, items on the ground {}, cause {}", time,
                        String.format("%.1f", Math.hypot(player.getX() - scene.x, player.getZ() - scene.z)), player.getBlockY(), player.getHealth(),
                        player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND), items,
                        player.isDeadOrDying() ? player.getCombatTracker().getDeathMessage().getString() : "-");
            });
        }
        if (time == shape.end() + 10) {
            minecraft.stop();
        }
    }

    @SubscribeEvent
    public static void onServerTickStart(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    public static void onServerTickEnd(ServerTickEvent.Post event) {
        worstTick = Math.max(worstTick, System.nanoTime() - tickStart);
    }

    private static void photographMouths(Minecraft minecraft, int step) {
        var server = minecraft.getSingleplayerServer();
        int perAge = CAMERA_SETTLE + 290;
        if (step / perAge >= WormAge.values().length) {
            minecraft.stop();
            return;
        }
        WormAge age = WormAge.values()[step / perAge];
        SinkholeShape shape = SinkholeShape.of(age);
        int time = step % perAge - CAMERA_SETTLE;
        if (time == -CAMERA_SETTLE) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                level.getEntities(ArrakisEntities.SINKHOLE.get(), hole -> true).forEach(SinkholeEntity::kill);
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.teleportTo(scene.x, WormTerrain.height(level, scene.x, scene.z) + shape.mouth() * 0.9, scene.z + shape.mouth() * 1.7);
            });
        }
        minecraft.player.getAbilities().flying = true;
        minecraft.player.setDeltaMovement(Vec3.ZERO);
        minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(scene.x, minecraft.player.getY() - shape.mouth() * 0.9 - shape.lid(), scene.z));
        if (time == 0) {
            server.execute(() -> SinkholeEntity.open(server.overworld(), new Vec3(scene.x, 0, scene.z), age));
        }
        if (time == shape.openAt() + 8) {
            Screenshot.grab(minecraft.gameDirectory, "mouth_" + age.getSerializedName() + ".png", minecraft.getMainRenderTarget(), message -> {});
        }
    }

    private static void photographSinkhole(Minecraft minecraft, int step) {
        var server = minecraft.getSingleplayerServer();
        SinkholeShape adult = SinkholeShape.of(WormAge.ADULT);
        int first = SPEED ? 0 : CAMERA_SETTLE + adult.end() + 20;
        WormAge age = step < first ? WormAge.ADULT : WormAge.GRANDFATHER;
        SinkholeShape shape = SinkholeShape.of(age);
        int time = (step < first ? step : step - first) - CAMERA_SETTLE;
        minecraft.player.getAbilities().flying = true;
        if (time == -CAMERA_SETTLE) {
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                double ground = WormTerrain.height(server.overworld(), scene.x, scene.z);
                player.teleportTo(scene.x + shape.radius() * 0.3, ground + shape.radius() * 1.25, scene.z + shape.radius() * 1.35);
            });
        }
        minecraft.player.setDeltaMovement(Vec3.ZERO);
        minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(scene.x, minecraft.player.getY() - shape.radius() * 1.5, scene.z));
        if (time == 0) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                Vec3 centre = new Vec3(scene.x, WormTerrain.height(level, scene.x, scene.z), scene.z);
                SinkholeEntity hole = SinkholeEntity.open(level, centre, age);
                Arrakis.LOGGER.info("PHOTO {} sinkhole opened: {}", age, hole);
                EntityType.COW.spawn(level, net.minecraft.core.BlockPos.containing(centre.add(shape.radius() * 0.6, 0, 0)), MobSpawnType.COMMAND);
            });
        }
        int[] shots = {shape.escape() - 5, shape.escape() + shape.rise() / 2, shape.openAt() + 5,
                Mth.lerpInt(0.4F, shape.closeAt(), shape.end()), Mth.lerpInt(0.65F, shape.closeAt(), shape.end()), shape.end() + 5};
        for (int i = 0; i < shots.length; i++) {
            if (time == shots[i] && !SPEED) {
                Screenshot.grab(minecraft.gameDirectory, "sinkhole_" + age.getSerializedName() + "_" + i + ".png",
                        minecraft.getMainRenderTarget(), message -> {});
            }
        }
        if (time % 20 == 0) {
            Arrakis.LOGGER.info("SPEED {} at {} of {}: {} fps, slowest server tick {} ms", age, time, shape.end(), minecraft.getFps(), worstTick / 1_000_000);
            worstTick = 0;
        }
        if (age == WormAge.GRANDFATHER && time > shape.end() + 10) {
            minecraft.stop();
        }
    }

    private static void createWorld(Minecraft minecraft) {
        var settings = new LevelSettings("photos", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel("photos-" + System.currentTimeMillis(), settings,
                new WorldOptions(7, true, false),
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
