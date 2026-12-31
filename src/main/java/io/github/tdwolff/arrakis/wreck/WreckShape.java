package io.github.tdwolff.arrakis.wreck;

import io.github.tdwolff.arrakis.registry.WreckBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Every block of one wreck. Its own coordinates have the nose towards +z, the middle at 0, and y = 0 as the first block
 * above the sand. It is turned to face one of the four directions. The same seed always gives the same wreck.
 */
public final class WreckShape {
    /** Nothing can be heard this close to any part of a wreck, and worms never come here. */
    public static final double SAFE = 7;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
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

    /** Sand drifted against the wreck. */
    private record Drift(double x, double z, double width, double length, double height) {
        double at(double atX, double atZ) {
            return height * Math.exp(-(Mth.square((atX - x) / width) + Mth.square((atZ - z) / length)));
        }
    }

    /**
     * A round hull lying along z.
     *
     * @param dip      how steeply the nose points down, in radians
     * @param turn     how far it is turned from the rest of the ship
     * @param taper    how much of its front narrows into a nose
     * @param point    how wide the very tip is, next to the rest
     * @param torn     how much of its back is torn open down to the ribs
     * @param windows  whether it has a cockpit
     */
    private record Hull(double x, double y, double z, double dip, double turn, double radius, double back, double front,
                        double taper, double point, double torn, double band, boolean windows) {}

    public final WreckTier tier;
    private final long seed;
    private final int turns;
    private final List<Part> parts;
    private final List<Drift> drifts;
    private Long2ObjectMap<BlockState> blocks;
    /** Plates lying loose on the sand, wherever its surface is. */
    private final List<int[]> debris = new ArrayList<>();

    public WreckShape(WreckTier tier, long seed, int turns) {
        this.tier = tier;
        this.seed = seed;
        this.turns = turns & 3;
        parts = switch (tier) {
            case SMALL -> List.of(new Part(0, -4, 0, 4, 2.4));
            case MEDIUM -> List.of(new Part(0, -13, 0, 13, 4.6), new Part(-4, -1, -11, -1, 3), new Part(12, -6, 15, -2, 3.5));
            case LARGE -> List.of(new Part(0, -34, 0, -9, 9), new Part(-8, -25, -20, -25, 5), new Part(8, -25, 13, -25, 5),
                    new Part(0, -9, 2, 18, 9), new Part(3, 18, 8, 39, 8.5));
        };
        drifts = switch (tier) {
            case SMALL -> List.of(new Drift(0, 4, 3, 3, 2.6), new Drift(-3, 1, 2.5, 4, 1.6));
            case MEDIUM -> List.of(new Drift(-7, 7, 4, 7, 3.6), new Drift(0, 15, 7, 4, 4), new Drift(6, 8, 3, 6, 2.2));
            case LARGE -> List.of(new Drift(-12, -14, 5, 9, 5), new Drift(12, -20, 5, 8, 3.6), new Drift(10, 40, 9, 6, 6),
                    new Drift(-4, 30, 6, 9, 4), new Drift(17, 26, 5, 8, 3), new Drift(-9, 4, 4, 7, 2));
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
        double localX = localX(x, z);
        double localZ = localZ(x, z);
        double height = 0;
        for (Drift drift : drifts) {
            height += drift.at(localX, localZ);
        }
        // Slopes away again outside, whatever the land does there.
        return height - Math.max(0, distance(x, z) - BEDDED);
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

    /** Where loose plates lie on the sand, as x and z. */
    public List<int[]> debris() {
        blocks();
        return debris;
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

    private Direction turned(Direction direction) {
        for (int i = 0; i < turns; i++) {
            direction = direction.getClockWise();
        }
        return direction;
    }

    /** Used while building, in the wreck's own coordinates. */
    private final class Yard {
        final Long2ObjectOpenHashMap<BlockState> cells = new Long2ObjectOpenHashMap<>();
        final Random random = new Random(seed);

        void put(int x, int y, int z, BlockState state) {
            cells.put(BlockPos.asLong(x, y, z), state);
        }

        BlockState get(int x, int y, int z) {
            return cells.get(BlockPos.asLong(x, y, z));
        }

        boolean isSolid(long cell) {
            BlockState state = cells.get(cell);
            return state != null && !state.isAir();
        }

        void box(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
            for (int x = x1; x <= x2; x++) {
                for (int y = y1; y <= y2; y++) {
                    for (int z = z1; z <= z2; z++) {
                        put(x, y, z, state);
                    }
                }
            }
        }

        /** Plating that has weathered: mostly bare, with patches of rust. */
        BlockState plate(int x, int y, int z) {
            return patch(x, y, z, 3, 1) < 0.2 ? rusted() : hull();
        }

        /** The same chance for a whole patch of blocks, from 0 to 1. */
        double patch(int x, int y, int z, int size, int salt) {
            long hash = seed + salt * 7919L;
            hash = hash * 6364136223846793005L + Math.floorDiv(x, size);
            hash = hash * 6364136223846793005L + Math.floorDiv(y, size);
            hash = hash * 6364136223846793005L + Math.floorDiv(z, size);
            hash ^= hash >>> 29;
            hash *= 0xBF58476D1CE4E5B9L;
            hash ^= hash >>> 32;
            return (hash >>> 11) * 0x1.0p-53;
        }

        void addHull(Hull hull) {
            int span = Mth.ceil(Math.max(-hull.back, hull.front) + hull.radius) + 1;
            for (int x = -span; x <= span; x++) {
                for (int z = -span; z <= span; z++) {
                    for (int y = -span; y <= span; y++) {
                        hullBlock(hull, x, y, z);
                    }
                }
            }
        }

        private void hullBlock(Hull hull, int offsetX, int offsetY, int offsetZ) {
            // Back into the hull's own directions.
            double ahead = offsetZ * Math.cos(hull.turn) + offsetX * Math.sin(hull.turn);
            double across = offsetX * Math.cos(hull.turn) - offsetZ * Math.sin(hull.turn);
            double along = ahead * Math.cos(hull.dip) - offsetY * Math.sin(hull.dip);
            double up = offsetY * Math.cos(hull.dip) + ahead * Math.sin(hull.dip);
            if (along < hull.back || along > hull.front) {
                return;
            }
            double nose = Mth.clamp((along - hull.front + hull.taper) / Math.max(0.01, hull.taper), 0, 1);
            double radius = hull.radius * (1 - (1 - hull.point) * nose * nose);
            double distance = Math.hypot(across, up);
            if (distance > radius) {
                return;
            }
            int x = Mth.floor(hull.x + offsetX + 0.5);
            int y = Mth.floor(hull.y + offsetY + 0.5);
            int z = Mth.floor(hull.z + offsetZ + 0.5);
            boolean tip = along > hull.front - 1;
            if (distance <= radius - 1.05 && !tip) {
                // Sand has filled the hull as high as it lies outside.
                if (y >= 0 && get(x, y, z) == null) {
                    put(x, y, z, AIR);
                }
                return;
            }
            boolean rib = Math.floorMod(Mth.floor(along - hull.back), 4) == 0;
            double opened = Mth.clamp((hull.back + hull.torn - along) / Math.max(0.01, hull.torn), 0, 1);
            double hole = opened > 0 ? 0.35 + 0.65 * opened : hull.radius < 3 ? 0 : 0.05;
            boolean gone = !tip && y >= 0 && patch(x, y, z, 2, 2) < hole;
            if (gone && !rib) {
                put(x, y, z, AIR);
            } else if (gone || rib && opened > 0) {
                put(x, y, z, frame());
            } else if (hull.windows && nose > 0.15 && nose < 0.75 && up > radius * 0.45 && Math.abs(across) < radius * 0.62) {
                put(x, y, z, WreckBlocks.VIEWPORT.get().defaultBlockState());
            } else if (Math.abs(along - hull.band) < Math.max(0.6, hull.radius * 0.22)) {
                put(x, y, z, patch(x, y, z, 2, 3) < 0.2 ? rusted() : WreckBlocks.PAINTED_HULL.get().defaultBlockState());
            } else {
                put(x, y, z, plate(x, y, z));
            }
        }

        /** Bare ribs standing in a row, broken off at different heights. */
        void ribs(double fromX, double toX, double middle, double radius, int from, int to, int spacing) {
            for (int z = from; z <= to; z += spacing) {
                double part = (z - from) / (double) Math.max(1, to - from);
                double centre = Mth.lerp(part, fromX, toX);
                double left = middle + radius * (0.1 + 0.95 * random.nextDouble());
                double right = middle + radius * (0.1 + 0.95 * random.nextDouble());
                for (int x = Mth.floor(centre - radius) - 1; x <= centre + radius + 1; x++) {
                    for (int y = -3; y <= middle + radius + 1; y++) {
                        double distance = Math.hypot(x - centre, y - middle);
                        if (distance <= radius && distance > radius - 1.15 && y <= (x < centre ? left : right)) {
                            put(x, y, z, patch(x, y, z, 3, 4) < 0.3 ? rusted() : frame());
                        }
                    }
                }
            }
        }

        /** Removes whatever is not joined to the ground, corner to corner at worst. */
        void dropLoose() {
            var held = new LongOpenHashSet();
            var queue = new LongArrayFIFOQueue();
            for (long cell : cells.keySet()) {
                if (isSolid(cell) && BlockPos.getY(cell) <= 0 && held.add(cell)) {
                    queue.enqueue(cell);
                }
            }
            while (!queue.isEmpty()) {
                long cell = queue.dequeueLong();
                for (int x = -1; x <= 1; x++) {
                    for (int y = -1; y <= 1; y++) {
                        for (int z = -1; z <= 1; z++) {
                            long next = BlockPos.offset(cell, x, y, z);
                            if (isSolid(next) && held.add(next)) {
                                queue.enqueue(next);
                            }
                        }
                    }
                }
            }
            cells.replaceAll((cell, state) -> state.isAir() || held.contains((long) cell) ? state : AIR);
        }

        /** Puts lockers on the sand inside the hull, against its walls and well apart. */
        void lockers(int count) {
            List<BlockPos> places = new ArrayList<>();
            for (long cell : sorted()) {
                BlockPos pos = BlockPos.of(cell);
                BlockState state = cells.get(cell);
                BlockState above = cells.get(BlockPos.asLong(pos.getX(), 1, pos.getZ()));
                if (pos.getY() == 0 && state.isAir() && (above == null || above.isAir()) && wall(pos) != null) {
                    places.add(pos);
                }
            }
            Collections.shuffle(places, random);
            List<BlockPos> chosen = new ArrayList<>();
            for (double apart = 6; chosen.size() < count && apart >= 1; apart--) {
                for (BlockPos pos : places) {
                    double least = apart * apart;
                    if (chosen.size() < count && chosen.stream().allMatch(other -> other.distSqr(pos) >= least)) {
                        chosen.add(pos);
                    }
                }
            }
            for (BlockPos pos : chosen) {
                put(pos.getX(), 0, pos.getZ(), WreckBlocks.LOCKER.get().defaultBlockState()
                        .setValue(LockerBlock.FACING, turned(wall(pos).getOpposite())));
            }
        }

        /** The side where a wall stands, with room to open the locker on the other. */
        private Direction wall(BlockPos pos) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState open = cells.get(pos.relative(side.getOpposite()).asLong());
                if (isSolid(pos.relative(side).asLong()) && open != null && open.isAir()) {
                    return side;
                }
            }
            return null;
        }

        /** Works some plates loose, where someone on the ground or the wreck can get at them. */
        void loosen(int count) {
            List<BlockPos> places = new ArrayList<>();
            for (long cell : sorted()) {
                BlockState state = cells.get(cell);
                BlockPos pos = BlockPos.of(cell);
                if (pos.getY() >= 0 && pos.getY() <= 6 && (state.is(WreckBlocks.HULL.get()) || state.is(WreckBlocks.RUSTED_HULL.get()))
                        && isOpen(pos)) {
                    places.add(pos);
                }
            }
            Collections.shuffle(places, random);
            places.stream().limit(count).forEach(pos -> put(pos.getX(), pos.getY(), pos.getZ(), WreckBlocks.LOOSE_PLATING.get().defaultBlockState()));
        }

        private boolean isOpen(BlockPos pos) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                BlockState state = cells.get(next.asLong());
                if (state == null ? next.getY() >= sandHere(next) : state.isAir()) {
                    return true;
                }
            }
            return false;
        }

        private double sandHere(BlockPos pos) {
            double height = 0;
            for (Drift drift : drifts) {
                height += drift.at(pos.getX(), pos.getZ());
            }
            return height;
        }

        /** Hash maps have no order of their own, so anything left to chance has to start from a settled one. */
        private long[] sorted() {
            long[] all = cells.keySet().toLongArray();
            Arrays.sort(all);
            return all;
        }
    }

    private static BlockState hull() {
        return WreckBlocks.HULL.get().defaultBlockState();
    }

    private static BlockState rusted() {
        return WreckBlocks.RUSTED_HULL.get().defaultBlockState();
    }

    private static BlockState frame() {
        return WreckBlocks.FRAME.get().defaultBlockState();
    }

    private static BlockState engine() {
        return WreckBlocks.ENGINE.get().defaultBlockState();
    }

    private Long2ObjectMap<BlockState> build() {
        Yard yard = new Yard();
        int fallen = switch (tier) {
            case SMALL -> pod(yard);
            case MEDIUM -> lighter(yard);
            case LARGE -> hauler(yard);
        };
        yard.dropLoose();
        yard.lockers(between(yard.random, tier.leastLockers, tier.mostLockers));
        int scrap = between(yard.random, tier.leastScrap, tier.mostScrap);
        yard.loosen(scrap - fallen);
        List<int[]> scattered = new ArrayList<>();
        for (int tries = 0; scattered.size() < fallen && tries < 1000; tries++) {
            int x = yard.random.nextInt(tier.reach * 2) - tier.reach;
            int z = yard.random.nextInt(tier.reach * 2) - tier.reach;
            double away = distanceLocal(x, z);
            if (away > 1 && away < 5 && Math.hypot(x, z) < tier.reach && scattered.stream().noneMatch(other -> Math.hypot(other[0] - x, other[1] - z) < 2)) {
                scattered.add(new int[] {x, z});
            }
        }
        var turned = new Long2ObjectOpenHashMap<BlockState>(yard.cells.size());
        yard.cells.long2ObjectEntrySet().fastForEach(entry -> {
            long cell = entry.getLongKey();
            turned.put(turned(BlockPos.getX(cell), BlockPos.getY(cell), BlockPos.getZ(cell)).asLong(), entry.getValue());
        });
        synchronized (debris) {
            if (debris.isEmpty()) {
                for (int[] place : scattered) {
                    BlockPos pos = turned(place[0], 0, place[1]);
                    debris.add(new int[] {pos.getX(), pos.getZ()});
                }
            }
        }
        return turned;
    }

    private double distanceLocal(double x, double z) {
        return parts.stream().mapToDouble(part -> part.distance(x, z)).min().orElse(0);
    }

    private static int between(Random random, int least, int most) {
        return least + random.nextInt(most - least + 1);
    }

    /** Nose down, hatch open, with its fin in the air. Returns how many loose plates lie around it. */
    private static int pod(Yard yard) {
        yard.addHull(new Hull(0, 1.1, 0, 0.3, 0, 2.6, -4, 4, 3, 0.5, 0, 1.4, false));
        // The hatch, thrown back.
        yard.box(1, 1, -2, 3, 3, -1, AIR);
        yard.box(3, 3, -2, 3, 4, -1, hull());
        yard.box(-1, 1, -5, 1, 3, -5, frame());
        yard.put(0, 2, -6, engine());
        yard.put(-1, 1, -6, engine());
        yard.put(1, 1, -6, engine());
        yard.box(0, 5, -4, 0, 5, -2, hull());
        yard.box(0, 6, -4, 0, 6, -3, hull());
        yard.put(0, 7, -4, rusted());
        yard.box(-4, 2, -4, -3, 2, -3, hull());
        yard.box(3, 2, -4, 4, 2, -3, hull());
        return 1;
    }

    /** Half swallowed by the sand, open at the back, with one wing on and the other lying beside it. */
    private static int lighter(Yard yard) {
        yard.addHull(new Hull(0, 2.2, 0, 0.11, 0, 5, -13, 13, 5, 0.45, 5, 5, true));
        yard.box(0, 7, -10, 0, 11, -7, hull());
        yard.box(0, 8, -11, 0, 11, -11, rusted());
        yard.box(0, 12, -11, 0, 12, -9, WreckBlocks.PAINTED_HULL.get().defaultBlockState());
        // Snapped short.
        for (int x = -11; x <= -5; x++) {
            int y = x < -8 ? 1 : 2;
            for (int z = -4 + (x < -9 ? 1 : 0); z <= 1; z++) {
                if (x > -10 || yard.patch(x, y, z, 1, 5) < 0.6) {
                    yard.put(x, y, z, yard.plate(x, y, z));
                }
            }
        }
        yard.box(-9, 0, -2, -9, 0, -1, frame());
        // The other one, with its engine.
        yard.box(11, 0, -8, 17, 0, -3, hull());
        yard.box(12, 1, -8, 14, 3, -2, frame());
        yard.box(12, 1, -5, 14, 3, -4, WreckBlocks.PAINTED_HULL.get().defaultBlockState());
        yard.box(12, 1, -9, 14, 3, -9, engine());
        yard.put(17, 0, -8, AIR);
        yard.put(17, 0, -3, rusted());
        return 4;
    }

    /** The stern with its engines, the bare ribs of the hold, and the bow lying on its own. */
    private static int hauler(Yard yard) {
        yard.ribs(0, 3, 4.5, 8.5, -8, 17, 4);
        yard.box(0, 0, -10, 1, 0, 20, frame());
        yard.addHull(new Hull(0, 5, -21, -0.03, 0, 9, -10, 11, 0, 1, 0, -4, false));
        // Its front end is where the ship broke, so it is ragged and open.
        for (int x = -10; x <= 10; x++) {
            for (int y = 0; y <= 15; y++) {
                for (int z = -13; z <= -9; z++) {
                    if (yard.isSolid(BlockPos.asLong(x, y, z)) && yard.patch(x, y, z, 2, 6) < (z + 14) * 0.17) {
                        yard.put(x, y, z, AIR);
                    }
                }
            }
        }
        for (int x = -9; x <= 9; x++) {
            for (int y = 0; y <= 14; y++) {
                if (Math.hypot(x, y - 5) <= 8.6) {
                    yard.put(x, y, -31, frame());
                }
            }
        }
        for (int[] nozzle : new int[][] {{-4, 3, 3}, {4, 3, 3}, {0, 10, 2}}) {
            for (int x = -4; x <= 4; x++) {
                for (int y = -4; y <= 4; y++) {
                    double distance = Math.hypot(x, y);
                    if (distance <= nozzle[2] + 0.5) {
                        for (int z = -35; z <= -32; z++) {
                            boolean wall = distance > nozzle[2] - 0.6;
                            if (wall || z == -32) {
                                yard.put(nozzle[0] + x, nozzle[1] + y, z, !wall ? engine()
                                        : z == -35 ? WreckBlocks.PAINTED_HULL.get().defaultBlockState() : frame());
                            }
                        }
                    }
                }
            }
        }
        // The fin, seen from far off.
        for (int y = 13; y <= 25; y++) {
            int front = -20 - (y - 13) / 3;
            for (int z = -30; z <= front; z++) {
                yard.put(0, y, z, y > 21 ? WreckBlocks.PAINTED_HULL.get().defaultBlockState() : yard.plate(0, y, z));
            }
        }
        for (int x = 8; x <= 21; x++) {
            int y = 4 - (x - 8) / 4;
            for (int z = -30; z <= -21 - (x - 8) / 4; z++) {
                if (x < 19 || yard.patch(x, y, z, 1, 5) < 0.55) {
                    yard.put(-x, y, z, yard.plate(-x, y, z));
                }
                if (x < 13 || x < 15 && yard.patch(x, y, z, 1, 7) < 0.5) {
                    yard.put(x, y, z, yard.plate(x, y, z));
                }
            }
        }
        yard.addHull(new Hull(5, 3.6, 28, 0.09, 0.2, 8.4, -10, 12, 10, 0.35, 5, 1, true));
        return 9;
    }
}
