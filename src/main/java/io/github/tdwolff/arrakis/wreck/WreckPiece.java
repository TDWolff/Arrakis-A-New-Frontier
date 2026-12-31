package io.github.tdwolff.arrakis.wreck;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.WreckBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** One whole wreck. It is saved with the world, so its safe zone outlasts the wreck itself. */
public final class WreckPiece extends StructurePiece {
    private static final int DEPTH = 12;
    private static final int HEIGHT = 30;

    /** The first block above the sand, in the middle of the wreck. */
    private final BlockPos middle;
    private final long seed;
    private final int turns;
    private final WreckShape shape;

    public WreckPiece(WreckTier tier, BlockPos middle, long seed, int turns) {
        super(WreckBlocks.PIECE.get(), 0, bounds(tier, middle));
        this.middle = middle;
        this.seed = seed;
        this.turns = turns;
        shape = new WreckShape(tier, seed, turns);
    }

    public WreckPiece(CompoundTag tag) {
        super(WreckBlocks.PIECE.get(), tag);
        middle = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        seed = tag.getLong("Seed");
        turns = tag.getInt("Turns");
        shape = new WreckShape(WreckTier.CODEC.byName(tag.getString("Tier"), WreckTier.SMALL), seed, turns);
    }

    /** Takes in the safe zone, so that the game can find the wreck from anywhere inside it. */
    private static BoundingBox bounds(WreckTier tier, BlockPos middle) {
        int reach = tier.reach + Mth.ceil(WreckShape.SAFE);
        return new BoundingBox(middle.getX() - reach, middle.getY() - DEPTH, middle.getZ() - reach,
                middle.getX() + reach, middle.getY() + HEIGHT, middle.getZ() + reach);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("X", middle.getX());
        tag.putInt("Y", middle.getY());
        tag.putInt("Z", middle.getZ());
        tag.putLong("Seed", seed);
        tag.putInt("Turns", turns);
        tag.putString("Tier", shape.tier.getSerializedName());
    }

    public WreckShape shape() {
        return shape;
    }

    public BlockPos middle() {
        return middle;
    }

    /** How many quarter turns it makes from its own directions. */
    public int turns() {
        return turns;
    }

    /** How far a place is from the nearest part of the wreck, seen from above. */
    public double distance(double x, double z) {
        return shape.distance(x - middle.getX() - 0.5, z - middle.getZ() - 0.5);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        BoundingBox area = getBoundingBox();
        for (int x = Math.max(box.minX(), area.minX()); x <= Math.min(box.maxX(), area.maxX()); x++) {
            for (int z = Math.max(box.minZ(), area.minZ()); z <= Math.min(box.maxZ(), area.maxZ()); z++) {
                column(level, x, z);
            }
        }
        for (int[] place : shape.debris()) {
            int x = middle.getX() + place[0];
            int z = middle.getZ() + place[1];
            if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) {
                level.setBlock(new BlockPos(x, surface(level, x, z), z), WreckBlocks.LOOSE_PLATING.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static int surface(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
    }

    private void column(WorldGenLevel level, int x, int z) {
        int dx = x - middle.getX();
        int dz = z - middle.getZ();
        int ground = surface(level, x, z) - middle.getY();
        int sand = Mth.floor(shape.sand(dx, dz) + 0.5);
        var pos = new BlockPos.MutableBlockPos(x, 0, z);
        BlockState drifted = ArrakisBlocks.DUNE_SAND.get().defaultBlockState();
        // Once there is a gap below, more sand would only fall.
        boolean held = true;
        for (int y = -DEPTH; y <= HEIGHT; y++) {
            pos.setY(middle.getY() + y);
            BlockState state = shape.at(dx, y, dz);
            if (state != null) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                held = !state.isAir();
            } else if (y >= ground && y < sand && held) {
                level.setBlock(pos, drifted, Block.UPDATE_CLIENTS);
            } else if (y >= ground) {
                held = false;
            } else if (!held) {
                // Sand that lay over what is now the inside of the hull.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
