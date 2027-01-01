package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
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

import java.util.ArrayList;
import java.util.List;

/** The spice that lies on the sand. The level remembers every block of it, so that it can take it back. */
public final class SpiceFields extends SavedData {
    private static final Factory<SpiceFields> FACTORY = new Factory<>(SpiceFields::new, SpiceFields::load);
    private static final String NAME = "arrakis_spice_fields";
    /** Without telling the blocks around it, or a whole dune could start to slide. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final class Field {
        final int x;
        final int z;
        final int radius;
        final LongArrayList spice;

        Field(int x, int z, int radius, LongArrayList spice) {
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.spice = spice;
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
            fields.add(new Field(blow.x(), blow.z(), blow.radius(), spice));
            setDirty();
        }
        return spice.size();
    }

    public static SpiceFields load(CompoundTag tag, HolderLookup.Provider registries) {
        var all = new SpiceFields();
        for (Tag entry : tag.getList("Fields", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) entry;
            all.fields.add(new Field(saved.getInt("X"), saved.getInt("Z"), saved.getInt("Radius"), new LongArrayList(saved.getLongArray("Spice"))));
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
            saved.putLongArray("Spice", field.spice.toLongArray());
            list.add(saved);
        }
        tag.put("Fields", list);
        return tag;
    }
}
