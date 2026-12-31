package io.github.tdwolff.arrakis.wreck;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Finds the nearest wreck of each size, whether or not its land has been made yet. */
public final class NearestWrecks {
    /** A wreck never moves, so each place is only looked into once. */
    private static final Map<ServerLevel, Map<WreckStructure, Map<Long, Optional<BlockPos>>>> KNOWN = new WeakHashMap<>();

    private NearestWrecks() {}

    /** Where the wreck meant for a chunk really lies, if there is one. */
    @FunctionalInterface
    public interface Lookup {
        Optional<BlockPos> middle(WreckStructure wreck, RandomSpreadStructurePlacement placement, ChunkPos chunk);
    }

    /** Leaves out any wreck the place itself is part of. */
    public static Map<WreckTier, BlockPos> of(ServerLevel level, Vec3 from, int furthest) {
        if (!level.structureManager().shouldGenerateStructures()) {
            return Map.of();
        }
        var known = KNOWN.computeIfAbsent(level, key -> new HashMap<>());
        return of(level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET), level.getSeed(), from, furthest, (wreck, placement, chunk) ->
                known.computeIfAbsent(wreck, key -> new HashMap<>()).computeIfAbsent(chunk.toLong(), key -> look(level, wreck, placement, chunk)));
    }

    public static Map<WreckTier, BlockPos> of(Registry<StructureSet> sets, long seed, Vec3 from, int furthest, Lookup lookup) {
        Map<WreckTier, BlockPos> found = new EnumMap<>(WreckTier.class);
        for (StructureSet set : sets) {
            for (var entry : set.structures()) {
                if (entry.structure().value() instanceof WreckStructure wreck && set.placement() instanceof RandomSpreadStructurePlacement placement) {
                    nearest(wreck, placement, seed, from, furthest, lookup).ifPresent(middle -> found.put(wreck.tier, middle));
                }
            }
        }
        return found;
    }

    private static Optional<BlockPos> nearest(WreckStructure wreck, RandomSpreadStructurePlacement placement, long seed, Vec3 from, int furthest, Lookup lookup) {
        int size = placement.spacing() * 16;
        // A wreck can end up a little closer than the chunk it was meant for.
        double slack = WreckStructure.DRIFT * Math.sqrt(2) + 16;
        double reach = furthest + slack;
        List<ChunkPos> chunks = new ArrayList<>();
        for (int column = Mth.floor((from.x - reach) / size); column <= Mth.floor((from.x + reach) / size); column++) {
            for (int row = Mth.floor((from.z - reach) / size); row <= Mth.floor((from.z + reach) / size); row++) {
                chunks.add(placement.getPotentialStructureChunk(seed, column * placement.spacing(), row * placement.spacing()));
            }
        }
        chunks.sort(Comparator.comparingDouble(chunk -> distance(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), from)));
        BlockPos best = null;
        double closest = furthest;
        for (ChunkPos chunk : chunks) {
            if (distance(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), from) - slack > closest) {
                // Looking takes a while, and nothing further out can be nearer.
                break;
            }
            BlockPos middle = lookup.middle(wreck, placement, chunk).orElse(null);
            if (middle != null) {
                double away = distance(middle.getX(), middle.getZ(), from);
                if (away > wreck.tier.reach && away <= closest) {
                    best = middle;
                    closest = away;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static double distance(int x, int z, Vec3 from) {
        return Math.hypot(x + 0.5 - from.x, z + 0.5 - from.z);
    }

    /** Asks the land itself where there is any, since land from before there were wrecks has none. */
    private static Optional<BlockPos> look(ServerLevel level, WreckStructure wreck, RandomSpreadStructurePlacement placement, ChunkPos chunk) {
        if (level.structureManager().checkStructurePresence(chunk, wreck, placement, false) == StructureCheckResult.START_NOT_PRESENT) {
            return Optional.empty();
        }
        StructureStart start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(wreck);
        return start == null || !start.isValid() ? Optional.empty()
                : start.getPieces().stream().filter(WreckPiece.class::isInstance).map(piece -> ((WreckPiece) piece).middle()).findFirst();
    }
}
