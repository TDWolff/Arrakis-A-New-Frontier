package io.github.tdwolff.arrakis.wreck;

import io.github.tdwolff.arrakis.registry.WreckBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/** The blocks of a wreck as it was designed, read from the mod's own files. docs/wrecks/ships.py makes those. */
final class WreckDesign {
    /** In the order the files count them. */
    private enum Kind { AIR, HULL, RUSTED, PAINTED, SCORCHED, FRAME, ENGINE, VIEWPORT, LOOSE, LOCKER, BLADE, BLADE_TIP, ARMOUR, DECK, WALL }

    private static final Kind[] KINDS = Kind.values();
    /** Wing blades use the numbers above these for standing on edge. */
    private static final int STEPS = 4;

    private WreckDesign() {}

    /** Every place the design has a say in. Air clears whatever is there, and places left out are left alone. */
    static Long2ObjectMap<BlockState> read(WreckTier tier) {
        String file = "/data/arrakis/wreck/" + tier.getSerializedName() + ".bin.gz";
        try (InputStream raw = WreckDesign.class.getResourceAsStream(file)) {
            if (raw == null) {
                throw new FileNotFoundException(file);
            }
            var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)));
            int count = in.readInt();
            var blocks = new Long2ObjectOpenHashMap<BlockState>(count);
            for (int i = 0; i < count; i++) {
                int x = in.readByte();
                int y = in.readByte();
                int z = in.readByte();
                Kind kind = KINDS[in.readByte()];
                blocks.put(BlockPos.asLong(x, y, z), state(kind, in.readByte()));
            }
            return blocks;
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read " + file, exception);
        }
    }

    private static BlockState state(Kind kind, int turns) {
        return switch (kind) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case HULL -> WreckBlocks.HULL.get().defaultBlockState();
            case RUSTED -> WreckBlocks.RUSTED_HULL.get().defaultBlockState();
            case PAINTED -> WreckBlocks.PAINTED_HULL.get().defaultBlockState();
            case SCORCHED -> WreckBlocks.SCORCHED_HULL.get().defaultBlockState();
            case FRAME -> WreckBlocks.FRAME.get().defaultBlockState();
            case ENGINE -> WreckBlocks.ENGINE.get().defaultBlockState()
                    .setValue(ShipEngineBlock.AXIS, turns % 2 == 0 ? Direction.Axis.Z : Direction.Axis.X);
            case VIEWPORT -> WreckBlocks.VIEWPORT.get().defaultBlockState();
            case LOOSE -> WreckBlocks.LOOSE_PLATING.get().defaultBlockState();
            case LOCKER -> WreckBlocks.LOCKER.get().defaultBlockState().setValue(LockerBlock.FACING, facing(turns));
            case BLADE -> blade(WreckBlocks.WING_BLADE.get().defaultBlockState(), turns);
            case BLADE_TIP -> blade(WreckBlocks.PAINTED_WING_BLADE.get().defaultBlockState(), turns);
            case ARMOUR -> WreckBlocks.ARMOUR.get().defaultBlockState();
            case DECK -> WreckBlocks.DECK.get().defaultBlockState();
            case WALL -> WreckBlocks.WALL.get().defaultBlockState();
        };
    }

    private static BlockState blade(BlockState state, int step) {
        return state.setValue(WingBladeBlock.STEP, step % STEPS).setValue(WingBladeBlock.UPRIGHT, step >= STEPS);
    }

    private static Direction facing(int turns) {
        Direction direction = Direction.NORTH;
        for (int i = 0; i < turns; i++) {
            direction = direction.getClockWise();
        }
        return direction;
    }
}
