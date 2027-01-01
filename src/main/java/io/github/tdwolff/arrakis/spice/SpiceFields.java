package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.SleptNights;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/** The spice that lies on the sand. The level remembers every block of it, so that it can take it back. */
public final class SpiceFields extends SavedData {
    private static final Factory<SpiceFields> FACTORY = new Factory<>(SpiceFields::new, SpiceFields::load);
    private static final String NAME = "arrakis_spice_fields";
    /** Without telling the blocks around it, or a whole dune could start to slide. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Two days. */
    public static final int LASTS = 2 * 24000;
    /** Worms keep away for a minute or two after a blow. */
    public static final int LEAST_CALM = 60 * 20;
    public static final int MOST_CALM = 120 * 20;
    private static final int CHECK_TICKS = 10;
    /** Blocks that turn back at once, at most. */
    private static final int AT_ONCE = 24;
    /** How far down to look for spice that has slid away. */
    private static final int SLID = 12;

    private static final class Field {
        final int x;
        final int z;
        final int radius;
        /** When what is left of it goes, counting nights slept through. */
        final long gone;
        /** When worms start to come for it, in the age of the world. */
        final long calm;
        final LongArrayList spice;
        /** What lay here when a storm came over. Anything out of range is only covered up once someone comes near. */
        final LongArrayList buried;

        Field(int x, int z, int radius, long gone, long calm, LongArrayList spice, LongArrayList buried) {
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.gone = gone;
            this.calm = calm;
            this.spice = spice;
            this.buried = buried;
        }
    }

    private final List<Field> fields = new ArrayList<>();

    public static SpiceFields of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Turns the top of the sand around a blow into spice. Rock, wrecks and anything built stay as they are. */
    public int lay(ServerLevel level, SpiceBlow blow) {
        RandomSource random = level.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        var spice = new LongArrayList();
        for (int dx = -blow.radius(); dx <= blow.radius(); dx++) {
            for (int dz = -blow.radius(); dz <= blow.radius(); dz++) {
                // Three soft lobes and a ragged edge.
                double edge = blow.radius() * (0.88 + 0.12 * Math.sin(Math.atan2(dz, dx) * 3 + turn)) - random.nextDouble() * 1.5;
                if (dx * dx + dz * dz > edge * edge) {
                    continue;
                }
                int x = blow.x() + dx;
                int z = blow.z() + dz;
                var pos = new BlockPos(x, WormTerrain.height(level, x, z) - 1, z);
                if (level.getBlockState(pos).is(ArrakisBlocks.DUNE_SAND)) {
                    level.setBlock(pos, SpiceBlocks.SPICE_SAND.get().defaultBlockState(), QUIETLY);
                    spice.add(pos.asLong());
                }
            }
        }
        if (!spice.isEmpty()) {
            fields.add(new Field(blow.x(), blow.z(), blow.radius(), age(level) + LASTS,
                    level.getGameTime() + random.nextIntBetweenInclusive(LEAST_CALM, MOST_CALM), spice, new LongArrayList()));
            setDirty();
        }
        return spice.size();
    }

    /** Whether steps on spice draw worms here. Not straight after a blow. */
    public static boolean drawsWorms(ServerLevel level, BlockPos pos) {
        SpiceFields all = level.getDataStorage().get(FACTORY, NAME);
        long now = level.getGameTime();
        // A time further off than any calm lasts means that the clock was set back.
        return all == null || all.fields.stream().noneMatch(field -> now < field.calm && field.calm - now <= MOST_CALM
                && Math.hypot(pos.getX() - field.x, pos.getZ() - field.z) <= field.radius + 1);
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % CHECK_TICKS == 0) {
            SpiceFields all = level.getDataStorage().get(FACTORY, NAME);
            if (all != null) {
                all.fade(level, age(level));
            }
        }
    }

    private static long age(ServerLevel level) {
        return level.getGameTime() + SleptNights.of(level).ticks();
    }

    /** Lets old spice sink away, a few blocks at a time. Land out of range waits until someone comes near. */
    public void fade(ServerLevel level, long age) {
        for (var all = fields.iterator(); all.hasNext(); ) {
            Field field = all.next();
            if (Sandstorms.isFierce(level, field.x, field.z)) {
                field.buried.addAll(field.spice);
                field.spice.clear();
                setDirty();
            }
            sink(level, field.buried, age >= field.gone ? null : field.spice);
            if (age >= field.gone) {
                sink(level, field.spice, null);
            }
            if (field.spice.isEmpty() && field.buried.isEmpty()) {
                all.remove();
                setDirty();
            }
        }
    }

    /** @param covered where to put spice with something over it, or null if that sinks away as well */
    private void sink(ServerLevel level, LongArrayList spice, LongArrayList covered) {
        int sunk = 0;
        for (int i = spice.size() - 1; i >= 0 && sunk < AT_ONCE; i--) {
            BlockPos at = BlockPos.of(spice.getLong(i));
            if (level.hasChunkAt(at)) {
                sunk++;
                BlockPos lies = find(level, at);
                if (lies != null && covered != null && WormTerrain.height(level, lies.getX(), lies.getZ()) > lies.getY() + 1) {
                    covered.add(at.asLong());
                } else if (lies != null) {
                    level.setBlock(lies, ArrakisBlocks.DUNE_SAND.get().defaultBlockState(), QUIETLY);
                }
                spice.removeLong(i);
                setDirty();
            }
        }
    }

    /** Where a block of spice lies now, or null if someone has dug it up. */
    private static BlockPos find(ServerLevel level, BlockPos laid) {
        for (int down = 0; down <= SLID; down++) {
            if (level.getBlockState(laid.below(down)).is(SpiceBlocks.SPICE_SAND)) {
                return laid.below(down);
            }
        }
        return null;
    }

    public static SpiceFields load(CompoundTag tag, HolderLookup.Provider registries) {
        var all = new SpiceFields();
        for (Tag entry : tag.getList("Fields", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) entry;
            all.fields.add(new Field(saved.getInt("X"), saved.getInt("Z"), saved.getInt("Radius"), saved.getLong("Gone"), saved.getLong("Calm"), 
                    new LongArrayList(saved.getLongArray("Spice")), new LongArrayList(saved.getLongArray("Buried"))));
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        for (Field field : fields) {
            var saved = new CompoundTag();
            saved.putInt("X", field.x);
            saved.putInt("Z", field.z);
            saved.putInt("Radius", field.radius);
            saved.putLong("Gone", field.gone);
            saved.putLong("Calm", field.calm);
            saved.putLongArray("Spice", field.spice.toLongArray());
            saved.putLongArray("Buried", field.buried.toLongArray());
            list.add(saved);
        }
        tag.put("Fields", list);
        return tag;
    }
}
