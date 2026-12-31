package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.WreckBlocks;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import io.github.tdwolff.arrakis.wreck.WreckPiece;
import io.github.tdwolff.arrakis.wreck.WreckStructure;
import io.github.tdwolff.arrakis.wreck.WreckTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Development only: ./gradlew runPhotos -Pphotos=wrecks. See {@link WormPhotographer}. */
final class WreckPhotographer {
    /** Where to stand, seen from the middle of a wreck in its own directions, and what to look at. */
    private record Shot(String name, WreckTier tier, Vec3 from, Vec3 at, long time) {}

    private static final long DAY = 3500;
    private static final long NIGHT = 17000;
    private static final List<Shot> SHOTS = List.of(
            new Shot("small_1", WreckTier.SMALL, new Vec3(9, 4, -9), new Vec3(0, 2, 0), DAY),
            new Shot("small_2", WreckTier.SMALL, new Vec3(-11, 5, 5), new Vec3(0, 2, 0), DAY),
            new Shot("medium_1", WreckTier.MEDIUM, new Vec3(20, 8, -22), new Vec3(1, 3, -2), DAY),
            new Shot("medium_2", WreckTier.MEDIUM, new Vec3(-22, 10, 14), new Vec3(0, 3, 0), DAY),
            new Shot("medium_inside", WreckTier.MEDIUM, new Vec3(0, 1.7, -14), new Vec3(0, 1.5, 6), DAY),
            new Shot("large_1", WreckTier.LARGE, new Vec3(48, 16, -22), new Vec3(0, 6, -4), DAY),
            new Shot("large_2", WreckTier.LARGE, new Vec3(-40, 22, 44), new Vec3(0, 6, 0), DAY),
            new Shot("large_inside", WreckTier.LARGE, new Vec3(1.5, 1.7, 14), new Vec3(0, 6, -20), DAY),
            new Shot("light", WreckTier.SMALL, new Vec3(-8, 2.6, -9), new Vec3(-4, 1.2, -3), NIGHT),
            new Shot("light_day", WreckTier.SMALL, new Vec3(-7, 2.6, -8), new Vec3(-4, 1.2, -3), DAY));
    private static final int NEW_PLACE = 160;
    private static final int SAME_PLACE = 40;

    private static int shot = -1;
    private static int wait;
    private static volatile WreckPiece wreck;
    private static WreckTier shown;

    private WreckPhotographer() {}

    static void tick(Minecraft minecraft, int step) {
        if (shot >= 0 && wait > 0) {
            Shot now = SHOTS.get(shot);
            // The server may take a while to find the next one.
            if (wreck == null || minecraft.player.getEyePosition().distanceTo(place(now.from)) > 3) {
                return;
            }
            wait--;
            minecraft.player.setDeltaMovement(Vec3.ZERO);
            minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, place(now.at));
            minecraft.options.hideGui = !now.name.startsWith("light");
            if (wait == 0) {
                Screenshot.grab(minecraft.gameDirectory, "wreck_" + now.name + ".png", minecraft.getMainRenderTarget(), message -> {});
            }
            return;
        }
        shot++;
        if (shot >= SHOTS.size()) {
            minecraft.stop();
            return;
        }
        Shot next = SHOTS.get(shot);
        boolean moving = next.tier != shown;
        shown = next.tier;
        wait = moving ? NEW_PLACE : SAME_PLACE;
        if (moving) {
            wreck = null;
        }
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            if (moving) {
                wreck = find(level, next.tier);
            }
            level.setDayTime(next.time);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            Vec3 at = place(next.from);
            player.teleportTo(at.x, at.y - player.getEyeHeight(), at.z);
            if (next.name.equals("light")) {
                layOut(level, player);
            }
        });
    }

    private static WreckPiece find(ServerLevel level, WreckTier tier) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var wanted = structures.holders().filter(holder -> holder.value() instanceof WreckStructure structure && structure.tier == tier).findFirst().orElseThrow();
        long started = System.nanoTime();
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(wanted), BlockPos.ZERO, 100, false);
        var chunk = new ChunkPos(found.getFirst());
        var start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(wanted.value());
        WreckPiece piece = (WreckPiece) start.getPieces().getFirst();
        Arrakis.LOGGER.info("WRECK {} at {}, {} ms to find", tier, piece.middle().toShortString(), (System.nanoTime() - started) / 1_000_000);
        return piece;
    }

    /** From a wreck's own directions to the world's. */
    private static Vec3 place(Vec3 local) {
        BlockPos middle = wreck.middle();
        Vec3 turned = switch (wreck.turns()) {
            case 0 -> local;
            case 1 -> new Vec3(-local.z, local.y, local.x);
            case 2 -> new Vec3(-local.x, local.y, -local.z);
            default -> new Vec3(local.z, local.y, -local.x);
        };
        return Vec3.atBottomCenterOf(middle).add(turned);
    }

    /** Sets out the lights, the plant and a locker beside the wreck, and fills the hotbar with what is new. */
    private static void layOut(ServerLevel level, ServerPlayer player) {
        put(level, -4, -4, ArrakisGear.SCRUB_TORCH.get().defaultBlockState(), 0);
        put(level, -6, -3, ArrakisGear.GLOWGLOBE.get().defaultBlockState(), 1);
        put(level, -3, -2, ArrakisGear.SAND_TUBER_PLANT.get().defaultBlockState(), 0);
        put(level, -5, -1, WreckBlocks.LOCKER.get().defaultBlockState(), 0);
        var items = List.of(ArrakisGear.STONE_PICK, ArrakisGear.STONE_SPADE, ArrakisGear.STONE_KNIFE, ArrakisGear.SALVAGED_PICK, ArrakisGear.SALVAGED_SPADE,
                ArrakisGear.SALVAGED_KNIFE, ArrakisGear.HULL_SCRAP, ArrakisGear.SEALING_RESIN, ArrakisGear.SAND_TUBER);
        for (int i = 0; i < items.size(); i++) {
            player.getInventory().setItem(i, new ItemStack(items.get(i).get()));
        }
        player.getInventory().selected = 3;
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(3));
    }

    private static void put(ServerLevel level, int x, int z, net.minecraft.world.level.block.state.BlockState state, int up) {
        BlockPos pos = BlockPos.containing(place(new Vec3(x, 0, z)));
        level.setBlockAndUpdate(new BlockPos(pos.getX(), WormTerrain.height(level, pos.getX(), pos.getZ()) + up, pos.getZ()), state);
    }
}
