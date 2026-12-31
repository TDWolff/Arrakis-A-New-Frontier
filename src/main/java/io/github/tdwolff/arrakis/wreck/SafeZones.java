package io.github.tdwolff.arrakis.wreck;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The quiet ground around wrecks. Players are never shown where it ends. */
public final class SafeZones {
    /** Wrecks whose own chunk was not loaded when they were looked up. */
    private static final Map<ServerLevel, Map<Long, List<WreckPiece>>> FAR = new WeakHashMap<>();

    private SafeZones() {}

    /** Whether a place is safe. */
    public static boolean covers(ServerLevel level, double x, double z) {
        return isWithin(level, x, z, 0);
    }

    /** Whether any safe ground lies within a distance of a place. Land that isn't loaded is taken to have none. */
    public static boolean isWithin(ServerLevel level, double x, double z, double distance) {
        int minX = SectionPos.blockToSectionCoord(Mth.floor(x - distance));
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(x + distance));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(z - distance));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(z + distance));
        for (int chunkX = minX; chunkX <= maxX; chunkX++) {
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
                for (WreckPiece wreck : wrecks(level, chunkX, chunkZ)) {
                    if (wreck.distance(x, z) <= WreckShape.SAFE + distance) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The wrecks whose safe ground reaches into a chunk. This is asked many times a tick, so it reads the chunk itself. The
     * game's own way of asking is far too slow.
     */
    private static List<WreckPiece> wrecks(ServerLevel level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null || chunk.getAllReferences().isEmpty()) {
            return List.of();
        }
        List<WreckPiece> found = new ArrayList<>(1);
        for (var entry : chunk.getAllReferences().entrySet()) {
            if (entry.getKey() instanceof WreckStructure structure) {
                for (long home : entry.getValue()) {
                    addWrecks(level, structure, home, found);
                }
            }
        }
        return found;
    }

    private static void addWrecks(ServerLevel level, WreckStructure structure, long home, List<WreckPiece> found) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(home), ChunkPos.getZ(home));
        if (chunk != null) {
            found.addAll(pieces(chunk.getStartForStructure(structure)));
            return;
        }
        // The middle of a large wreck can be out of range while its edge is not. That is worth looking up once.
        found.addAll(FAR.computeIfAbsent(level, key -> new HashMap<>()).computeIfAbsent(home, key ->
                pieces(level.getChunk(ChunkPos.getX(home), ChunkPos.getZ(home), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure))));
    }

    private static List<WreckPiece> pieces(StructureStart start) {
        return start == null || !start.isValid() ? List.of()
                : start.getPieces().stream().filter(WreckPiece.class::isInstance).map(WreckPiece.class::cast).toList();
    }
}
