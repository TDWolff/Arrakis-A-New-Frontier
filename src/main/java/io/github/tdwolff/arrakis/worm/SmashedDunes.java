package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The gaps that worms leave in thin dunes. The level itself remembers every block taken and puts it back later, so gaps
 * heal after a reload too, and those out of range wait until someone comes near.
 */
public final class SmashedDunes extends SavedData {
    private static final Factory<SmashedDunes> FACTORY = new Factory<>(SmashedDunes::new, SmashedDunes::load);
    private static final String NAME = "arrakis_smashed_dunes";

    /** How long a gap stays open. Longer than the grandfather takes to pass through it. */
    public static final int OPEN_TICKS = 20 * 75;
    /** Sand comes back one block at a time, this often, and never too much at once. */
    private static final int FILL_TICKS = 4;
    private static final int FILL_AT_ONCE = 400;
    /** Lumps smaller than this are not worth smashing. */
    private static final int SMALLEST = 2;
    /** Half the width of the gap, in worm widths. Near its edges only half as much is taken. */
    private static final double REACH = 0.45;
    private static final double EDGE = 0.38;
    /** Whole blocks thrown each tick, at most. The grandfather would throw far too many, so it only wipes them away. */
    private static final int THROWN = 4;
    /** The furthest a thrown block flies. */
    private static final int FLIGHT = 40;

    /** One column of a gap. Its blocks are listed from the bottom up. */
    private static final class Column {
        final int x;
        final int z;
        int bottom;
        final List<BlockState> taken;
        long due;

        Column(int x, int z, int bottom, List<BlockState> taken, long due) {
            this.x = x;
            this.z = z;
            this.bottom = bottom;
            this.taken = taken;
            this.due = due;
        }

        int top() {
            return bottom + taken.size();
        }
    }

    /** Oldest first. */
    private final Long2ObjectLinkedOpenHashMap<Column> columns = new Long2ObjectLinkedOpenHashMap<>();

    public static SmashedDunes of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % FILL_TICKS == 0) {
            SmashedDunes dunes = level.getDataStorage().get(FACTORY, NAME);
            if (dunes != null) {
                dunes.fill(level, level.getGameTime());
            }
        }
    }

    /** Whether something stands where a worm has just smashed the sand away from under it. */
    boolean isOver(Entity entity) {
        Column column = columns.get(ChunkPos.asLong(entity.getBlockX(), entity.getBlockZ()));
        return column != null && entity.getY() < column.top() + 0.5;
    }

    /**
     * Smashes whatever is too thin to climb in front of a worm's nose.
     *
     * @param mayBreakBuilds whether things built on the sand break too. Otherwise the sand under them stays
     */
    void smash(ServerLevel level, Vec3 nose, Vec3 ahead, WormAge age, boolean mayBreakBuilds) {
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        var done = new LongOpenHashSet();
        List<BlockPos> loose = new ArrayList<>();
        for (double across = -REACH * age.width; across <= REACH * age.width; across += 0.5) {
            for (double forward = 0; forward <= 1; forward += 0.5) {
                Vec3 at = nose.add(side.scale(across)).add(ahead.scale(forward));
                int x = Mth.floor(at.x);
                int z = Mth.floor(at.z);
                if (done.add(ChunkPos.asLong(x, z)) && level.hasChunkAt(new BlockPos(x, 0, z))) {
                    double extra = WormTerrain.thinPart(level, x, z, ahead, side, age.width);
                    if (extra >= SMALLEST) {
                        double share = Math.abs(across) > EDGE * age.width ? 0.5 : 1;
                        take(level, x, z, WormTerrain.ground(level, x, z) - Mth.floor(extra * share), mayBreakBuilds, loose);
                    }
                }
            }
        }
        if (age != WormAge.GRANDFATHER) {
            throwSome(level, loose, nose, ahead, side, age);
        }
    }

    /** Takes the sand of one column, from its top down to a height. Anything else in there stops it. */
    private void take(ServerLevel level, int x, int z, int bottom, boolean mayBreakBuilds, List<BlockPos> loose) {
        int top = SinkholeEntity.sandTop(level, x, z);
        if (top < bottom) {
            return;
        }
        if (mayBreakBuilds || SinkholeEntity.isBare(level, new BlockPos(x, top + 1, z))) {
            SinkholeEntity.breakBuilds(level, x, z);
        } else {
            return;
        }
        List<BlockState> taken = new ArrayList<>();
        var pos = new BlockPos.MutableBlockPos(x, top, z);
        for (; pos.getY() >= bottom; pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(WormHearing.CARRIES_VIBRATIONS)) {
                break;
            }
            taken.addFirst(SinkholeEntity.scattered(state));
            loose.add(pos.immutable());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), SinkholeEntity.QUIETLY);
        }
        if (taken.isEmpty()) {
            return;
        }
        long key = ChunkPos.asLong(x, z);
        Column before = columns.remove(key);
        if (before != null && before.bottom == top + 1) {
            // Smashed again while it was still filling up.
            taken.addAll(before.taken);
        }
        columns.putAndMoveToLast(key, new Column(x, z, pos.getY() + 1, taken, level.getGameTime() + OPEN_TICKS));
        setDirty();
    }

    /** Hurls a few of the blocks out of the way. They are only for show, and vanish where they land. */
    private static void throwSome(ServerLevel level, List<BlockPos> loose, Vec3 nose, Vec3 ahead, Vec3 side, WormAge age) {
        // Sand that flew into land that is standing still would hang there in mid-air.
        if (!level.isPositionEntityTicking(BlockPos.containing(nose.add(ahead.scale(FLIGHT))))) {
            return;
        }
        RandomSource random = level.getRandom();
        double force = Math.sqrt(age.width) * 0.09;
        for (int i = 0; i < THROWN && !loose.isEmpty(); i++) {
            BlockPos from = loose.remove(random.nextInt(loose.size()));
            var block = EntityType.FALLING_BLOCK.create(level);
            if (block == null) {
                return;
            }
            var tag = new CompoundTag();
            tag.put("BlockState", NbtUtils.writeBlockState(ArrakisBlocks.DUNE_SAND.get().defaultBlockState()));
            tag.putInt("Time", 1);
            tag.putBoolean("DropItem", false);
            tag.putBoolean("CancelDrop", true);
            block.load(tag);
            block.setPos(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
            double out = Mth.clamp(Vec3.atCenterOf(from).subtract(nose).dot(side) / (age.width * REACH), -1, 1);
            block.setDeltaMovement(ahead.scale(age.chargeSpeed * (1 + random.nextDouble() * 0.6))
                    .add(side.scale(force * (out + random.nextDouble() * 0.6 - 0.3)))
                    .add(0, force * (0.8 + random.nextDouble() * 1.2), 0));
            level.addFreshEntity(block);
        }
    }

    /** Lets the sand slide back, from the bottom up, wherever a gap has been open for long enough. */
    public void fill(ServerLevel level, long now) {
        int filled = 0;
        List<? extends SinkholeEntity> holes = null;
        for (var all = columns.values().iterator(); all.hasNext() && filled < FILL_AT_ONCE; ) {
            Column column = all.next();
            // A time further off than any gap stays open means that the clock was set back. Those are due as well.
            if (column.due > now && column.due <= now + OPEN_TICKS) {
                continue;
            }
            BlockPos pos = new BlockPos(column.x, column.bottom, column.z);
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            if (holes == null) {
                holes = level.getEntities(ArrakisEntities.SINKHOLE.get(), hole -> !hole.isRemoved());
            }
            if (holes.stream().anyMatch(hole -> hole.covers(column.x, column.z))) {
                // Whatever came back now would be swallowed for good.
                continue;
            }
            filled++;
            setDirty();
            if (!level.getBlockState(pos).canBeReplaced()) {
                // Someone built here. The rest of the dune would only end up inside it.
                all.remove();
                continue;
            }
            for (Entity entity : level.getEntities((Entity) null, new AABB(pos), entity -> entity.isAlive() && !entity.isSpectator() && !(entity instanceof WormEntity))) {
                entity.teleportTo(entity.getX(), pos.getY() + 1, entity.getZ());
            }
            level.setBlock(pos, column.taken.removeFirst(), SinkholeEntity.QUIETLY);
            column.bottom++;
            if (column.taken.isEmpty()) {
                all.remove();
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        List<BlockState> palette = new ArrayList<>();
        var data = new IntArrayList();
        long[] due = new long[columns.size()];
        int count = 0;
        for (Column column : columns.values()) {
            due[count++] = column.due;
            data.add(column.x);
            data.add(column.z);
            data.add(column.bottom);
            data.add(column.taken.size());
            for (BlockState state : column.taken) {
                int id = palette.indexOf(state);
                if (id < 0) {
                    id = palette.size();
                    palette.add(state);
                }
                data.add(id);
            }
        }
        var states = new ListTag();
        palette.forEach(state -> states.add(NbtUtils.writeBlockState(state)));
        tag.put("Palette", states);
        tag.putIntArray("Taken", data.toIntArray());
        tag.putLongArray("Due", due);
        return tag;
    }

    public static SmashedDunes load(CompoundTag tag, HolderLookup.Provider registries) {
        var dunes = new SmashedDunes();
        List<BlockState> palette = new ArrayList<>();
        for (Tag state : tag.getList("Palette", Tag.TAG_COMPOUND)) {
            palette.add(NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), (CompoundTag) state));
        }
        int[] data = tag.getIntArray("Taken");
        long[] due = tag.getLongArray("Due");
        int next = 0;
        for (int i = 0; i < data.length; ) {
            int x = data[i++];
            int z = data[i++];
            int bottom = data[i++];
            List<BlockState> taken = new ArrayList<>();
            for (int left = data[i++]; left > 0; left--) {
                taken.add(palette.get(data[i++]));
            }
            dunes.columns.put(ChunkPos.asLong(x, z), new Column(x, z, bottom, taken, due[next++]));
        }
        return dunes;
    }
}
