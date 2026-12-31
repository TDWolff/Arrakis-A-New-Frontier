package io.github.tdwolff.arrakis.wreck;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tdwolff.arrakis.registry.WreckBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** Lays wrecks on open sand, where it is fairly level and well away from any rock. */
public final class WreckStructure extends Structure {
    public static final MapCodec<WreckStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), WreckTier.CODEC.fieldOf("tier").forGetter(structure -> structure.tier)
    ).apply(instance, WreckStructure::new));

    private static final int TRIES = 12;
    /** How far from the chunk it was meant for a wreck may end up while looking for level sand. */
    private static final int DRIFT = 40;
    /** The rock mask where the sand ends. See the biomes of the world preset. */
    private static final double ROCK = 0.2;
    /** Just above the flat sand, where every rock formation is at its widest. */
    private static final int FORMATION_HEIGHT = 66;
    private static final int ROCK_STEP = 8;

    public final WreckTier tier;

    public WreckStructure(StructureSettings settings, WreckTier tier) {
        super(settings);
        this.tier = tier;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var random = context.random();
        for (int i = 0; i < TRIES; i++) {
            int x = context.chunkPos().getMiddleBlockX() + random.nextInt(DRIFT * 2 + 1) - DRIFT;
            int z = context.chunkPos().getMiddleBlockZ() + random.nextInt(DRIFT * 2 + 1) - DRIFT;
            if (isNearRock(context, x, z)) {
                continue;
            }
            int ground = levelGround(context, x, z);
            if (ground != Integer.MIN_VALUE) {
                BlockPos middle = new BlockPos(x, ground, z);
                long seed = random.nextLong();
                int turns = random.nextInt(4);
                return Optional.of(new GenerationStub(middle, pieces -> pieces.addPiece(new WreckPiece(tier, middle, seed, turns))));
            }
        }
        return Optional.empty();
    }

    private boolean isNearRock(GenerationContext context, int x, int z) {
        var router = context.randomState().router();
        int far = tier.reach + tier.clearance;
        for (int dx = -far; dx <= far; dx += ROCK_STEP) {
            for (int dz = -far; dz <= far; dz += ROCK_STEP) {
                if (router.continents().compute(new DensityFunction.SinglePointContext(x + dx, 0, z + dz)) > ROCK
                        || router.veinGap().compute(new DensityFunction.SinglePointContext(x + dx, FORMATION_HEIGHT, z + dz)) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The usual height of the sand under a wreck, or MIN_VALUE if it is too uneven. */
    private int levelGround(GenerationContext context, int x, int z) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        int total = 0;
        int step = tier.reach * 2 / 5;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int height = context.chunkGenerator().getBaseHeight(x + dx * step, z + dz * step, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                lowest = Math.min(lowest, height);
                highest = Math.max(highest, height);
                total += height;
                if (highest - lowest > tier.unevenness) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return Math.round(total / 25F);
    }

    @Override
    public StructureType<?> type() {
        return WreckBlocks.STRUCTURE.get();
    }
}
