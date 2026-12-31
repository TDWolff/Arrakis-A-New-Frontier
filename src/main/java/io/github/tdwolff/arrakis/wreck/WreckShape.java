package io.github.tdwolff.arrakis.wreck;

import io.github.tdwolff.arrakis.registry.WreckBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Every block of one wreck, from its {@link WreckDesign}. Its own coordinates have the nose towards +z, the middle at 0, and y = 0 as the first block
 * above the sand. It is turned to face one of the four directions. The same seed always gives the same wreck.
 */
public final class WreckShape {
    /** Nothing can be heard this close to any part of a wreck, and worms never come here. */
    public static final double SAFE = 7;

    /** Loose plates are never higher than this. */
    private static final int REACHABLE = 6;
    /** Within this of the wreck, hollows in the sand are filled in, so that it never hangs in the air. */
    private static final double BEDDED = 4;

    /** Part of the outline: everything within a distance of a line on the ground. */
    private record Part(double x1, double z1, double x2, double z2, double thickness) {
        double distance(double x, double z) {
            double dx = x2 - x1;
            double dz = z2 - z1;
            double length = dx * dx + dz * dz;
            double along = length == 0 ? 0 : Mth.clamp(((x - x1) * dx + (z - z1) * dz) / length, 0, 1);
            return Math.hypot(x - x1 - dx * along, z - z1 - dz * along) - thickness;
        }
    }

    /** Sand drifted against the wreck, or, below zero, a trench that it ploughed. */
    private record Drift(double x, double z, double width, double length, double height) {
        double at(double atX, double atZ) {
            return height * Math.exp(-(Mth.square((atX - x) / width) + Mth.square((atZ - z) / length)));
        }
    }

    public final WreckTier tier;
    private final long seed;
    private final int turns;
    private final List<Part> parts;
    private final List<Drift> drifts;
    private Long2ObjectMap<BlockState> blocks;

    public WreckShape(WreckTier tier, long seed, int turns) {
        this.tier = tier;
        this.seed = seed;
        this.turns = turns & 3;
        parts = switch (tier) {
            // The body, a wing to each side, one folded back, the one that broke off, the tail and what lies by the door.
            case SMALL -> List.of(new Part(0, -11, 0, 5, 2.8), new Part(-4, 0, -22, 2, 1.6), new Part(4, 0, 22, 3, 1.6), new Part(5, -4, 8, -17, 1.8),
                    new Part(-5, -3, -8, -3, 1.6), new Part(-10, -8.5, -13, -8.5, 1.4), new Part(-4, -12.5, 4, -12.5, 1.6), new Part(5, 0, 11, 7, 2));
            case MEDIUM -> List.of(new Part(-3.5, -4, 3.5, -4, 9), new Part(0, 3, 0, 12, 6.5), new Part(-3, -17, 2, -19, 1));
            // The stern, the bow, and three slabs that came off.
            case LARGE -> List.of(new Part(0, -31, 0, 6, 15.5), new Part(3, 14, 3, 27, 14.5), new Part(3, 27, 3, 43, 7),
                    new Part(22, 14, 22, 18, 3.5), new Part(-21, 16, -21, 20, 3.5), new Part(24, -25, 24, -23, 3.5));
        };
        drifts = switch (tier) {
            case SMALL -> List.of(new Drift(0, 8, 4.4, 2.8, 2.7), new Drift(-3.4, -12, 1.6, 8, 1.3), new Drift(3.6, -13, 1.6, 7, 1),
                    new Drift(0, -13, 2, 8.5, -2.9), new Drift(-4.5, 4, 2.2, 3.5, 1.2));
            case MEDIUM -> List.of(new Drift(-14, -1, 3.2, 9, 2.6), new Drift(-8, 13, 6, 3.6, 2), new Drift(3, 18, 6, 3, 1.3));
            case LARGE -> List.of(new Drift(-18, -14, 6, 16, 6.4), new Drift(-15, 14, 6, 9, 3.6), new Drift(-10, 38, 9, 9, 4.6),
                    new Drift(14, 42, 8, 7, 3.2), new Drift(19, 26, 5, 8, 3), new Drift(4, -46, 10, 5, 3));
        };
    }

    /** How far a place is from the nearest part of the wreck, seen from above. Below zero on top of it. */
    public double distance(double x, double z) {
        double localX = localX(x, z);
        double localZ = localZ(x, z);
        double nearest = Double.MAX_VALUE;
        for (Part part : parts) {
            nearest = Math.min(nearest, part.distance(localX, localZ));
        }
        return nearest;
    }

    /** How high the sand should lie at a place, in blocks above the ground around it. Far below zero away from the wreck. */
    double sand(double x, double z) {
        double height = drifted(localX(x, z), localZ(x, z));
        // Slopes away again outside, whatever the land does there.
        return height - Math.max(0, distance(x, z) - BEDDED);
    }

    /** How deep a trench runs here, in blocks, or 0 for none. */
    int trench(double x, double z) {
        return Math.max(0, -Mth.floor(drifted(localX(x, z), localZ(x, z)) + 0.5));
    }

    private double drifted(double localX, double localZ) {
        double height = 0;
        for (Drift drift : drifts) {
            height += drift.at(localX, localZ);
        }
        return height;
    }

    /** What belongs at a place, or null for whatever is already there. Air clears the inside of the hull. */
    public BlockState at(int x, int y, int z) {
        return blocks().get(BlockPos.asLong(x, y, z));
    }

    /** Every place that is not left alone. */
    public Long2ObjectMap<BlockState> blocks() {
        Long2ObjectMap<BlockState> built = blocks;
        if (built == null) {
            // Chunks are made on several threads at once. Building it twice does no harm.
            built = build();
            blocks = built;
        }
        return built;
    }

    private double localX(double x, double z) {
        return switch (turns) {
            case 0 -> x;
            case 1 -> z;
            case 2 -> -x;
            default -> -z;
        };
    }

    private double localZ(double x, double z) {
        return switch (turns) {
            case 0 -> z;
            case 1 -> -x;
            case 2 -> -z;
            default -> x;
        };
    }

    /** From the wreck's own coordinates to the world's directions. */
    private BlockPos turned(int x, int y, int z) {
        return switch (turns) {
            case 0 -> new BlockPos(x, y, z);
            case 1 -> new BlockPos(-z, y, x);
            case 2 -> new BlockPos(-x, y, -z);
            default -> new BlockPos(z, y, -x);
        };
    }

    private Rotation rotation() {
        return switch (turns) {
            case 0 -> Rotation.NONE;
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            default -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    private Long2ObjectMap<BlockState> build() {
        Long2ObjectMap<BlockState> design = WreckDesign.read(tier);
        loosen(design);
        var turned = new Long2ObjectOpenHashMap<BlockState>(design.size());
        for (var entry : design.long2ObjectEntrySet()) {
            long cell = entry.getLongKey();
            turned.put(turned(BlockPos.getX(cell), BlockPos.getY(cell), BlockPos.getZ(cell)).asLong(), entry.getValue().rotate(rotation()));
        }
        return turned;
    }

    /** Works some plates loose, different ones in every wreck, where someone on the sand or on the wreck can get at them. */
    private void loosen(Long2ObjectMap<BlockState> design) {
        var random = new Random(seed);
        List<BlockPos> places = new ArrayList<>();
        int loose = tier.leastScrap + random.nextInt(tier.mostScrap - tier.leastScrap + 1);
        // Hash maps have no order of their own, so what is left to chance has to start from a settled one.
        long[] cells = design.keySet().toLongArray();
        Arrays.sort(cells);
        for (long cell : cells) {
            BlockState state = design.get(cell);
            BlockPos pos = BlockPos.of(cell);
            if (state.is(WreckBlocks.LOOSE_PLATING.get())) {
                loose--;
            } else if (pos.getY() >= 0 && pos.getY() <= REACHABLE && isOpen(design, pos) && (state.is(WreckBlocks.HULL.get())
                    || state.is(WreckBlocks.RUSTED_HULL.get()) || state.is(WreckBlocks.ARMOUR.get()))) {
                places.add(pos);
            }
        }
        Collections.shuffle(places, random);
        places.stream().limit(Math.max(0, loose)).forEach(pos -> design.put(pos.asLong(), WreckBlocks.LOOSE_PLATING.get().defaultBlockState()));
    }

    private boolean isOpen(Long2ObjectMap<BlockState> design, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            BlockState state = design.get(next.asLong());
            if (state == null ? next.getY() >= drifted(next.getX(), next.getZ()) : state.isAir()) {
                return true;
            }
        }
        return false;
    }
}
