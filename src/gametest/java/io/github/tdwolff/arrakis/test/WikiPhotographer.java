package io.github.tdwolff.arrakis.test;

import com.mojang.authlib.GameProfile;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.farm.DampCropBlock;
import io.github.tdwolff.arrakis.farm.DampSandBlock;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.DewCollectorBlock;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Development only: ./gradlew runPhotos -Pphotos=wiki (or wiki:farm,storm for some of them) stages the pictures for the wiki. See {@link WormPhotographer}. */
final class WikiPhotographer {
    /** Gets a scene ready on the server, and says where its middle is and which way it faces. */
    private interface Stage {
        Place set(ServerLevel level);
    }

    /** The camera stands this far behind the middle, to its right and above it. */
    private record Place(Vec3 middle, Vec3 ahead) {
        Vec3 at(double forward, double right, double up) {
            return middle.add(ahead.scale(forward)).add(-ahead.z * right, up, ahead.x * right);
        }
    }

    private record Shot(String name, Stage stage, long time, int fov, double[] from, double[] to, double storm) {}

    private static final double CALM = Double.NaN;
    private static final int NEW_PLACE = 180;
    private static final int SAME_PLACE = 50;
    private static final int SEARCH = 140;

    private static final Stage VISIT = level -> new Place(Vec3.atBottomCenterOf(findTerrace(level)), new Vec3(-1, 0, 0));
    private static final Stage FARM = WikiPhotographer::farm;
    private static final Stage MOUSE = WikiPhotographer::mouse;
    private static final Stage LOOKOUT = WikiPhotographer::lookout;
    private static final Stage SHELTER = WikiPhotographer::shelter;
    private static final Stage DUNE = WikiPhotographer::dune;
    private static final Stage CAMP = WikiPhotographer::camp;
    private static final Stage THUMPER = WikiPhotographer::thumper;

    private static final List<Shot> SHOTS = Stream.of(
            // Land that is dug up before anyone has been there stays dark, so the camera goes there first.
            new Shot("farm_0", VISIT, 12500, 50, new double[] {-4.2, 2.4, 1.9}, new double[] {1, -0.2, 0.7}, CALM),
            new Shot("farm_1", FARM, 12500, 50, new double[] {-4.2, 2.4, 1.9}, new double[] {1, -0.2, 0.7}, CALM),
            new Shot("farm_2", FARM, 12900, 50, new double[] {-4, -3, 1.7}, new double[] {1, 0, 0.7}, CALM),
            new Shot("farm_3", FARM, 11900, 50, new double[] {-3, 5.2, 2}, new double[] {0.3, 0, 0.5}, CALM),
            new Shot("camp_1", CAMP, 13300, 50, new double[] {-4.5, -2.6, 1.8}, new double[] {0.5, 0, 0.8}, CALM),
            new Shot("camp_2", CAMP, 13500, 50, new double[] {-4.5, 1.8, 1.9}, new double[] {0.5, 0, 0.8}, CALM),
            new Shot("mouse_1", MOUSE, 13500, 40, new double[] {-2.4, 0.9, 0.7}, new double[] {0, 0, 0.4}, CALM),
            new Shot("mouse_2", MOUSE, 18000, 50, new double[] {-3, 1.8, 1}, new double[] {0, -0.2, 0.7}, CALM),
            new Shot("storm_1", LOOKOUT, 5000, 70, new double[] {-5, 1, 3.5}, new double[] {30, 0, 0}, -130),
            new Shot("storm_2", LOOKOUT, 5000, 70, new double[] {-5, 1, 3.5}, new double[] {30, 0, 2}, -80),
            new Shot("storm_3", LOOKOUT, 5000, 70, new double[] {-5, 1, 3.5}, new double[] {30, 0, 4}, -45),
            new Shot("shelter", SHELTER, 5000, 60, new double[] {-3.6, 1.6, 1.8}, new double[] {1, -0.3, 1.3}, 150),
            new Shot("suit_1", DUNE, 2200, 50, new double[] {3.4, 1.2, 1.3}, new double[] {0, 0.3, 1.15}, CALM),
            new Shot("suit_2", DUNE, 11300, 50, new double[] {4.2, -1.6, 0.9}, new double[] {0, 0, 1.15}, CALM),
            new Shot("suit_3", DUNE, 11800, 60, new double[] {-4.5, 2, 2}, new double[] {2, 0, 1.2}, CALM),
            new Shot("thumper_1", THUMPER, 11000, 55, new double[] {-3.2, 1.2, 1.5}, new double[] {0, 0, 0.5}, CALM),
            new Shot("thumper_2", THUMPER, 2500, 55, new double[] {3, 1.5, 1.2}, new double[] {0, 0, 0.5}, CALM)).filter(shot -> isWanted(shot.name)).toList();

    private static int shot = -1;
    private static int wait;
    private static volatile Place place;
    private static Vec3 dunes;
    private static RemotePlayer model;
    private static BlockPos terrace;

    private WikiPhotographer() {}

    private static boolean isWanted(String name) {
        String[] mode = System.getProperty("arrakis.photos", "").split(":");
        return mode.length < 2 || Stream.of(mode[1].split(",")).anyMatch(name::startsWith);
    }

    static void tick(Minecraft minecraft, Vec3 scene) {
        dunes = scene;
        var server = minecraft.getSingleplayerServer();
        if (shot >= 0 && wait > 0) {
            Shot now = SHOTS.get(shot);
            if (place == null) {
                return;
            }
            Vec3 eye = spot(now.from);
            if (minecraft.player.getEyePosition().distanceTo(eye) > 2) {
                return;
            }
            wait--;
            minecraft.player.getAbilities().flying = true;
            minecraft.player.setDeltaMovement(Vec3.ZERO);
            minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, spot(now.to));
            if (wait == 45) {
                // Light that arrived late would leave black patches.
                minecraft.levelRenderer.allChanged();
            }
            if (wait == 20) {
                dress(minecraft, now.stage == DUNE || now.stage == SHELTER);
            }
            if (wait == 0) {
                Screenshot.grab(minecraft.gameDirectory, "wiki_" + now.name + ".png", minecraft.getMainRenderTarget(), message -> {});
            }
            return;
        }
        Shot last = shot >= 0 ? SHOTS.get(shot) : null;
        if (++shot >= SHOTS.size()) {
            minecraft.stop();
            return;
        }
        Shot next = SHOTS.get(shot);
        boolean moving = last == null || last.stage != next.stage;
        wait = moving ? NEW_PLACE : SAME_PLACE;
        minecraft.options.fov().set(next.fov);
        int until = wait;
        if (moving) {
            place = null;
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            level.setDayTime(next.time);
            if (moving) {
                level.getEntities(ArrakisEntities.DESERT_MOUSE.get(), mouse -> true).forEach(Entity::discard);
            }
            Place ready = moving ? next.stage.set(level) : place;
            level.getEntities(EntityType.ITEM, item -> true).forEach(Entity::discard);
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            Vec3 at = ready.at(next.from[0], next.from[1], next.from[2]);
            player.teleportTo(at.x, at.y - player.getEyeHeight(), at.z);
            storm(level, player, ready, next.storm, until);
            Arrakis.LOGGER.info("WIKI {} at {} facing {}", next.name, ready.middle, ready.ahead);
            place = ready;
        });
    }

    private static Vec3 spot(double[] place) {
        return WikiPhotographer.place.at(place[0], place[1], place[2]);
    }

    /** Someone in a full suit, who only exists on this screen. */
    private static void dress(Minecraft minecraft, boolean wanted) {
        if (model != null) {
            model.remove(Entity.RemovalReason.DISCARDED);
            model = null;
        }
        if (!wanted) {
            return;
        }
        model = new RemotePlayer(minecraft.level, new GameProfile(new UUID(0, 0), "Fremen")) {
            @Override
            public boolean isModelPartShown(PlayerModelPart part) {
                return true;
            }
        };
        Vec3 at = place.middle;
        model.setId(-4711);
        float yaw = (float) Math.toDegrees(Math.atan2(-place.ahead.x, place.ahead.z)) + (SHOTS.get(shot).stage == SHELTER ? 150 : 0);
        model.moveTo(at.x, at.y, at.z, yaw, 0);
        model.yRotO = model.yBodyRot = model.yBodyRotO = yaw;
        model.yHeadRot = model.yHeadRotO = yaw - 15;
        // The second half of the list is the real thing, from the helmet down.
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < slots.length; i++) {
            model.setItemSlot(slots[i], ArrakisBlocks.SUITS.get(slots.length + i).toStack());
        }
        minecraft.level.addEntity(model);
    }

    /** Has the front of a storm this many blocks past the middle when the picture is taken. */
    private static void storm(ServerLevel level, ServerPlayer player, Place place, double depth, int until) {
        Sandstorms.of(level).stop(level);
        if (Double.isNaN(depth)) {
            return;
        }
        var saved = new CompoundTag();
        saved.putLong("Start", level.getGameTime() + until - Sandstorm.WARNING - Math.round(depth / Sandstorm.SPEED));
        saved.putDouble("X", place.middle.x);
        saved.putDouble("Z", place.middle.z);
        saved.putFloat("Heading", (float) Math.atan2(-place.ahead.z, -place.ahead.x));
        var tag = new CompoundTag();
        tag.put("Storm", saved);
        level.getDataStorage().set("arrakis_sandstorms", Sandstorms.load(tag, level.registryAccess()));
        Sandstorms.onLogin(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
    }

    private static int height(ServerLevel level, double x, double z) {
        // Ground that isn't loaded has no height.
        level.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        return WormTerrain.height(level, x, z);
    }

    private static boolean isSand(ServerLevel level, int x, int z) {
        return level.getBlockState(new BlockPos(x, height(level, x, z) - 1, z)).is(ArrakisBlocks.DUNE_SAND);
    }

    private static boolean isRock(ServerLevel level, int x, int z) {
        BlockState state = level.getBlockState(new BlockPos(x, height(level, x, z) - 1, z));
        return state.is(ArrakisBlocks.DESERT_ROCK) || state.is(ArrakisBlocks.DARK_DESERT_ROCK);
    }

    /** The flattest piece of rock near the start with an open view to the west, where the sun goes down. */
    private static BlockPos findTerrace(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos best = terrace;
        int least = Integer.MAX_VALUE;
        for (int x = spawn.getX() - SEARCH; terrace == null && x <= spawn.getX() + SEARCH; x += 3) {
            for (int z = spawn.getZ() - SEARCH; z <= spawn.getZ() + SEARCH; z += 3) {
                if (!isRock(level, x, z)) {
                    continue;
                }
                int y = height(level, x, z);
                // Further up there is nothing but sky behind it.
                int off = y > 85 ? 1000 : 0;
                for (int dx = -5; dx <= 6; dx++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        off += Math.abs(height(level, x + dx, z + dz) - y) + (isRock(level, x + dx, z + dz) ? 0 : 2);
                    }
                }
                for (int dx = 8; dx <= 160; dx += 8) {
                    off += 4 * Math.max(0, height(level, x - dx, z) - y + 1);
                }
                if (off < least) {
                    least = off;
                    best = new BlockPos(x, y, z);
                }
            }
        }
        terrace = best;
        return best;
    }

    /** The same, cleared and made level. */
    private static BlockPos terrace(ServerLevel level) {
        BlockPos best = findTerrace(level);
        for (BlockPos pos : BlockPos.betweenClosed(best.offset(-5, -2, -5), best.offset(6, 5, 5))) {
            if (pos.getY() >= best.getY()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            } else if (level.getBlockState(pos).isAir() || pos.getY() == best.getY() - 1 && !level.getBlockState(pos).is(ArrakisBlocks.DARK_DESERT_ROCK)) {
                level.setBlock(pos, ArrakisBlocks.DESERT_ROCK.get().defaultBlockState(), 3);
            }
        }
        return best;
    }

    private static Place farm(ServerLevel level) {
        BlockPos ground = terrace(level);
        for (int dz = -3; dz <= 3; dz += 3) {
            BlockPos at = ground.offset(0, 0, dz);
            level.setBlockAndUpdate(at, ArrakisBlocks.DEW_COLLECTOR.get().defaultBlockState()
                    .setValue(DewCollectorBlock.FACING, Direction.EAST).setValue(DewCollectorBlock.WATER, 12));
            var dew = new CompoundTag();
            dew.putInt("Dew", 7500);
            level.getBlockEntity(at).loadWithComponents(dew, level.registryAccess());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                plant(level, at.relative(side), side == Direction.WEST && dz == 0 ? 4 : side == Direction.NORTH ? 2 : side == Direction.SOUTH && dz == 3 ? 1 : 3);
            }
        }
        level.setBlockAndUpdate(ground.offset(3, 0, -4), ArrakisGear.SCRUB_TORCH.get().defaultBlockState());
        return new Place(Vec3.atBottomCenterOf(ground), new Vec3(-1, 0, 0));
    }

    /** Ages 0 to 3 are a tuber, and 4 is a grown scrub bush. */
    private static void plant(ServerLevel level, BlockPos pos, int age) {
        level.setBlockAndUpdate(pos.below(), FarmBlocks.DAMP_SAND.get().defaultBlockState().setValue(DampSandBlock.COVERED, age < 3));
        level.setBlockAndUpdate(pos, age == 4 ? ArrakisBlocks.SCRUB_BUSH.get().defaultBlockState()
                : age == 3 ? ArrakisGear.SAND_TUBER_PLANT.get().defaultBlockState()
                : FarmBlocks.SAND_TUBER_CROP.get().defaultBlockState().setValue(DampCropBlock.AGE, age));
        var grown = new CompoundTag();
        grown.putDouble("Growth", age == 1 ? 6000 : age == 2 ? 13000 : 0);
        level.getBlockEntity(pos.below()).loadWithComponents(grown, level.registryAccess());
    }

    private static Place camp(ServerLevel level) {
        BlockPos ground = terrace(level);
        BlockState bed = ArrakisGear.THATCH_BED.get().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlock(ground.offset(0, 0, 1), bed.setValue(BedBlock.PART, BedPart.FOOT), 2);
        level.setBlock(ground, bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
        level.setBlockAndUpdate(ground.offset(-1, 1, -1), ArrakisGear.GLOWGLOBE.get().defaultBlockState());
        level.setBlockAndUpdate(ground.offset(-2, 0, 2), ArrakisBlocks.DEW_COLLECTOR.get().defaultBlockState().setValue(DewCollectorBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(ground.offset(1, 0, 3), ArrakisGear.SCRUB_TORCH.get().defaultBlockState());
        level.setBlockAndUpdate(ground.offset(-1, 0, -3), Blocks.CRAFTING_TABLE.defaultBlockState());
        return new Place(Vec3.atBottomCenterOf(ground), new Vec3(-1, 0, 0));
    }

    /** Level sand with a high wall of rock right behind it. */
    private static Place cliff(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        Place best = null;
        int most = Integer.MIN_VALUE;
        for (int x = spawn.getX() - SEARCH; x <= spawn.getX() + SEARCH; x++) {
            for (int z = spawn.getZ() - SEARCH; z <= spawn.getZ() + SEARCH; z++) {
                if (!isSand(level, x, z)) {
                    continue;
                }
                int y = height(level, x, z);
                for (Direction wall : Direction.Plane.HORIZONTAL) {
                    int score = 0;
                    for (int side = -3; side <= 3; side++) {
                        Direction across = wall.getClockWise();
                        score += Math.min(8, height(level, x + wall.getStepX() * 3 + across.getStepX() * side, z + wall.getStepZ() * 3 + across.getStepZ() * side) - y);
                        for (int back = 0; back <= 6; back++) {
                            int bx = x - wall.getStepX() * back + across.getStepX() * side;
                            int bz = z - wall.getStepZ() * back + across.getStepZ() * side;
                            score -= 3 * Math.abs(height(level, bx, bz) - y);
                        }
                    }
                    if (score > most) {
                        most = score;
                        best = new Place(new Vec3(x + 0.5, y, z + 0.5), Vec3.atLowerCornerOf(wall.getNormal()));
                    }
                }
            }
        }
        Arrakis.LOGGER.info("WIKI cliff scores {}", most);
        return best;
    }

    private static Place mouse(ServerLevel level) {
        Place cliff = cliff(level);
        var mouse = ArrakisEntities.DESERT_MOUSE.get().spawn(level, BlockPos.containing(cliff.middle), MobSpawnType.COMMAND);
        mouse.setNoAi(true);
        // A torch just out of the picture, since the moon alone leaves the mouse too dark to make out.
        Vec3 lamp = cliff.at(-3, -2.5, 0);
        level.setBlockAndUpdate(new BlockPos(Mth.floor(lamp.x), height(level, lamp.x, lamp.z), Mth.floor(lamp.z)), ArrakisGear.SCRUB_TORCH.get().defaultBlockState());
        float yaw = (float) Math.toDegrees(Math.atan2(cliff.ahead.x, -cliff.ahead.z)) + 35;
        mouse.moveTo(cliff.middle.x, cliff.middle.y, cliff.middle.z, yaw, 0);
        mouse.setYHeadRot(yaw - 20);
        mouse.setYBodyRot(yaw);
        return cliff;
    }

    /** The edge of a high rock with nothing but low ground in front of it for as far as anyone can see. */
    private static Place lookout(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        Place best = null;
        double most = -1000;
        for (int x = spawn.getX() - SEARCH; x <= spawn.getX() + SEARCH; x += 2) {
            for (int z = spawn.getZ() - SEARCH; z <= spawn.getZ() + SEARCH; z += 2) {
                if (!isRock(level, x, z)) {
                    continue;
                }
                int y = height(level, x, z);
                for (int turn = 0; turn < 8; turn++) {
                    Vec3 ahead = new Vec3(Math.cos(turn * Math.PI / 4), 0, Math.sin(turn * Math.PI / 4));
                    double score = Math.min(y, 110) - 6 * Math.abs(height(level, x - ahead.x * 5, z - ahead.z * 5) - y);
                    for (int far = 8; far <= 200; far += 12) {
                        for (int side = -1; side <= 1; side++) {
                            int there = height(level, x + ahead.x * far - ahead.z * far * 0.4 * side, z + ahead.z * far + ahead.x * far * 0.4 * side);
                            score -= 2 * Math.max(0, there - y + 8);
                        }
                    }
                    if (score > most) {
                        most = score;
                        best = new Place(new Vec3(x + 0.5, y, z + 0.5), ahead);
                    }
                }
            }
        }
        Arrakis.LOGGER.info("WIKI lookout scores {}", most);
        return best;
    }

    /** Behind a wall of rock, which the wind comes over. */
    private static Place shelter(ServerLevel level) {
        Place cliff = cliff(level);
        // Loose stones would poke through the boots.
        level.removeBlock(BlockPos.containing(cliff.middle), false);
        return cliff;
    }

    /** The highest dune near the middle of the open sand. */
    private static Place crest(ServerLevel level) {
        BlockPos best = null;
        for (int dx = -48; dx <= 48; dx++) {
            for (int dz = -48; dz <= 48; dz++) {
                int x = (int) dunes.x + dx;
                int z = (int) dunes.z + dz;
                int y = height(level, x, z);
                if (isSand(level, x, z) && (best == null || y > best.getY())) {
                    best = new BlockPos(x, y, z);
                }
            }
        }
        return new Place(Vec3.atBottomCenterOf(best), new Vec3(1, 0, 0));
    }

    private static Place dune(ServerLevel level) {
        return crest(level);
    }

    private static Place thumper(ServerLevel level) {
        Place crest = crest(level);
        level.setBlockAndUpdate(BlockPos.containing(crest.middle), ArrakisBlocks.THUMPER.get().defaultBlockState());
        return crest;
    }
}
