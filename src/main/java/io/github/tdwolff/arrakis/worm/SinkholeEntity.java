package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * A feeding worm: the ground trembles, sinks into a bowl and opens onto a mouth, then heals. It remembers every natural
 * block it takes and always puts them back: at the end, when it is removed, or after the world is loaded again.
 */
public class SinkholeEntity extends Entity {
    public static final ResourceKey<DamageType> SWALLOWED = ResourceKey.create(Registries.DAMAGE_TYPE, Arrakis.id("swallowed"));

    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(SinkholeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIME = SynchedEntityData.defineId(SinkholeEntity.class, EntityDataSerializers.INT);

    /** Changes blocks without telling their neighbours, or the sand around the hole would fall in. */
    static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int SYNC_TICKS = 20;
    /** How far below the top of a column to look for sand, through floors built on it. */
    private static final int SEARCH = 24;
    /** Sand at least this deep lets the hole go on into the bedrock-deep stone below. Shallower sand lies on an outcrop. */
    private static final int DEEP_SAND = 6;

    /** A column of ground. Taken blocks are listed from the top down. */
    private static final class Column {
        final int x;
        final int z;
        final int top;
        final double distance;
        final List<BlockState> taken = new ArrayList<>();
        int limit;
        int sand;
        boolean cleared;

        Column(int x, int z, int top, double distance, int limit) {
            this.x = x;
            this.z = z;
            this.top = top;
            this.distance = distance;
            this.limit = limit;
        }

        int surface() {
            return top + 1 - taken.size();
        }
    }

    private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
    private int time;
    /** Client only: ticks to stand still until the server catches up. */
    private int waiting;

    public SinkholeEntity(EntityType<? extends SinkholeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Opens a sinkhole as near as possible to a place. Returns null if there is too much rock for a mouth to fit. */
    public static SinkholeEntity open(ServerLevel level, Vec3 place, WormAge age) {
        BlockPos centre = findRoom(level, place, age);
        if (centre == null) {
            return null;
        }
        SinkholeEntity hole = new SinkholeEntity(ArrakisEntities.SINKHOLE.get(), level);
        hole.entityData.set(AGE, age.ordinal());
        hole.setPos(centre.getX() + 0.5, centre.getY() + 1, centre.getZ() + 0.5);
        hole.survey(level);
        level.addFreshEntity(hole);
        return hole;
    }

    public static boolean hasRoom(ServerLevel level, Vec3 place, WormAge age) {
        return findRoom(level, place, age) != null;
    }

    /** The top sand block nearest to a place where a mouth fits, or null. */
    private static BlockPos findRoom(ServerLevel level, Vec3 place, WormAge age) {
        SinkholeShape shape = SinkholeShape.of(age);
        double step = Math.max(1, shape.mouth() / 3);
        for (double shift = 0; shift <= shape.radius(); shift += step) {
            for (int i = 0; i < (shift == 0 ? 1 : 8); i++) {
                double angle = i * Math.PI / 4;
                int x = Mth.floor(place.x + Math.cos(angle) * shift);
                int z = Mth.floor(place.z + Math.sin(angle) * shift);
                if (!SafeZones.isWithin(level, x + 0.5, z + 0.5, shape.radius()) && hasRoomForMouth(level, x, z, shape)) {
                    return new BlockPos(x, sandTop(level, x, z), z);
                }
            }
        }
        return null;
    }

    private static boolean hasRoomForMouth(ServerLevel level, int x, int z, SinkholeShape shape) {
        int radius = Mth.ceil(shape.ledgeRadius());
        int spacing = Math.max(1, radius / 6);
        for (int dx = -radius; dx <= radius; dx += spacing) {
            for (int dz = -radius; dz <= radius; dz += spacing) {
                if (dx * dx + dz * dz <= radius * radius) {
                    if (!level.hasChunkAt(new BlockPos(x + dx, 0, z + dz))) {
                        return false;
                    }
                    int top = sandTop(level, x + dx, z + dz);
                    if (top == Integer.MIN_VALUE || digLimit(level, x + dx, top, z + dz, DEEP_SAND) < DEEP_SAND) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** The highest sand of a column that thick rock doesn't cover, or MIN_VALUE. */
    static int sandTop(Level level, int x, int z) {
        int surface = WormTerrain.height(level, x, z) - 1;
        var pos = new BlockPos.MutableBlockPos(x, surface, z);
        int rock = 0;
        for (int i = 0; i < SEARCH; i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(WormHearing.CARRIES_VIBRATIONS)) {
                return pos.getY();
            }
            if (state.is(WormHearing.WORM_PROOF) && ++rock >= WormHearing.SAFE_ROCK) {
                break;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** How many blocks may be taken from a column, starting at its sand. */
    private static int digLimit(Level level, int x, int top, int z, int wanted) {
        var pos = new BlockPos.MutableBlockPos(x, top, z);
        int sand = 0;
        for (int depth = 0; depth < wanted; depth++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(WormHearing.CARRIES_VIBRATIONS)) {
                sand++;
            } else if (!state.is(WormHearing.WORM_PROOF) || sand < DEEP_SAND) {
                return depth;
            }
        }
        return wanted;
    }

    private void survey(ServerLevel level) {
        SinkholeShape shape = shape();
        int centreX = getBlockX();
        int centreZ = getBlockZ();
        int reach = Mth.ceil(shape.radius());
        boolean mayBreakBuilds = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                int x = centreX + dx;
                int z = centreZ + dz;
                if (distance >= shape.radius() || !level.hasChunkAt(new BlockPos(x, 0, z))) {
                    continue;
                }
                int top = sandTop(level, x, z);
                if (top == Integer.MIN_VALUE || !mayBreakBuilds && !isBare(level, new BlockPos(x, top + 1, z))) {
                    continue;
                }
                int wanted = Math.max(shape.fullDepth() + top - (getBlockY() - 1), Mth.ceil(shape.depth())) + 1;
                columns.put(ChunkPos.asLong(x, z), new Column(x, z, top, distance, wanted));
            }
        }
    }

    /** Whether nothing built stands here. Plants, stones and bait are taken even where worms may not break builds. */
    static boolean isBare(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || (state.is(ArrakisBlocks.THUMPER) || state.getBlock() instanceof BushBlock || state.is(ArrakisBlocks.LOOSE_STONE)) && level.getBlockState(pos.above()).isAir();
    }

    public WormAge age() {
        return WormAge.BY_ID.apply(entityData.get(AGE));
    }

    public SinkholeShape shape() {
        return SinkholeShape.of(age());
    }

    public double time(float partialTick) {
        return waiting > 0 ? time : time + partialTick;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AGE, WormAge.JUVENILE.ordinal());
        builder.define(TIME, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (TIME.equals(key) && level().isClientSide) {
            // Skips ahead if this game has fallen behind, but only ever waits if it is early, so nothing moves backwards.
            int early = time - entityData.get(TIME);
            waiting = early > 3 ? early : 0;
            time = early < -3 ? entityData.get(TIME) : time;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (waiting > 0) {
            waiting--;
            return;
        }
        time++;
        SinkholeShape shape = shape();
        if (level() instanceof ServerLevel level) {
            if (time % SYNC_TICKS == 0) {
                entityData.set(TIME, time);
            }
            if (time == shape.trembleEnd()) {
                float volume = (float) Math.max(2, shape.radius() / 6);
                float pitch = age() == WormAge.GRANDFATHER ? 0.65F : age() == WormAge.ADULT ? 1 : 1.25F;
                level.playSound(null, getX(), getY(), getZ(), ArrakisEntities.WORM_SINKHOLE.get(), SoundSource.HOSTILE, volume, pitch);
            }
            moveSand(level, shape);
            moveEntities(level, shape);
            if (time >= shape.end()) {
                discard();
            }
        } else {
            pullLocalPlayer(shape);
            spray(shape);
        }
    }

    private void moveSand(ServerLevel level, SinkholeShape shape) {
        int ground = getBlockY() - 1;
        for (Column column : columns.values()) {
            // Chunks take turns, so that a large hole costs a little every tick instead of a lot at once.
            if (Math.floorMod((column.x >> 4) + (column.z >> 4) * 2 + time, shape.step()) != 0 && time < shape.end()) {
                continue;
            }
            int wanted = Math.min(column.limit, shape.depthAt(column.distance, column.top - ground, time));
            while (column.taken.size() < wanted && take(level, column)) {}
            while (column.taken.size() > wanted) {
                putBack(level, column);
            }
        }
    }

    private boolean take(ServerLevel level, Column column) {
        if (!column.cleared) {
            column.cleared = true;
            clearBuilds(level, column);
        }
        BlockPos pos = new BlockPos(column.x, column.top - column.taken.size(), column.z);
        BlockState state = level.getBlockState(pos);
        if (state.is(WormHearing.CARRIES_VIBRATIONS)) {
            column.sand++;
        } else if (!state.is(WormHearing.WORM_PROOF) || column.sand < DEEP_SAND) {
            // An outcrop, a cave or something built down here.
            column.limit = column.taken.size();
            return false;
        }
        column.taken.add(scattered(state));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
        return true;
    }

    /** Sand comes back dry after a worm has been through it, and without its spice. */
    static BlockState scattered(BlockState state) {
        return state.is(FarmBlocks.DAMP_SAND) || state.is(SpiceBlocks.SPICE_SAND) ? ArrakisBlocks.DUNE_SAND.get().defaultBlockState() : state;
    }

    /** Breaks whatever stands on the sand at one spot. */
    static void breakBuilds(ServerLevel level, int x, int z) {
        int top = level.hasChunkAt(new BlockPos(x, 0, z)) ? sandTop(level, x, z) : Integer.MIN_VALUE;
        if (top != Integer.MIN_VALUE) {
            clearBuilds(level, new Column(x, z, top, 0, 0));
        }
    }

    /** Nothing built on the sand is safe. Whatever stands on it breaks and falls in. */
    private static void clearBuilds(ServerLevel level, Column column) {
        var pos = new BlockPos.MutableBlockPos(column.x, column.top + 1, column.z);
        for (int i = 0; i < SEARCH; i++, pos.move(0, 1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(level, pos) < 0) {
                return;
            }
            level.destroyBlock(pos, !state.is(ArrakisBlocks.THUMPER), null);
        }
    }

    private static void putBack(ServerLevel level, Column column) {
        BlockState state = column.taken.removeLast();
        BlockPos pos = new BlockPos(column.x, column.top - column.taken.size(), column.z);
        if (level.getBlockState(pos).canBeReplaced()) {
            level.setBlock(pos, state, QUIETLY);
        }
    }

    private void restoreAll(ServerLevel level) {
        for (Column column : columns.values()) {
            while (!column.taken.isEmpty()) {
                putBack(level, column);
            }
        }
        liftBuried(level);
        columns.clear();
    }

    boolean covers(int x, int z) {
        return columns.containsKey(ChunkPos.asLong(x, z));
    }

    private AABB reach(SinkholeShape shape) {
        return new AABB(getX() - shape.radius(), getY() - shape.fullDepth() - 8, getZ() - shape.radius(),
                getX() + shape.radius(), getY() + 12, getZ() + shape.radius());
    }

    private void moveEntities(ServerLevel level, SinkholeShape shape) {
        double lid = getY() - shape.lid();
        double bottom = getY() - shape.fullDepth();
        boolean open = time > shape.escape() + shape.rise() / 2 && time <= shape.closedAt();
        boolean leaving = open && time >= shape.closeAt();
        for (Entity entity : level.getEntities(this, reach(shape), SinkholeEntity::canBeTaken)) {
            double distance = entity.position().subtract(position()).horizontalDistance();
            if (distance >= shape.radius()) {
                continue;
            }
            // The sand carries them down, so the drop itself doesn't hurt.
            entity.resetFallDistance();
            // Hitting the bottom of the throat kills at once. Anything still on the teeth goes down with the worm.
            boolean landed = entity.getY() < bottom + 1.5 || entity.onGround() && entity.getY() < lid - shape.throat() * 0.5;
            if (distance < shape.shaftRadius() && (open && landed || leaving && entity.getY() < lid + 1)) {
                swallow(level, entity);
            } else if (!(entity instanceof Player)) {
                pull(entity, shape);
            }
        }
        if (time >= shape.healAt()) {
            liftBuried(level);
        }
    }

    static boolean canBeTaken(Entity entity) {
        return entity.isAlive() && !(entity instanceof WormEntity) && !(entity instanceof SinkholeEntity)
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** Kills or destroys whatever is in the mouth. Nothing it carried can be recovered. */
    public static void swallow(ServerLevel level, Entity entity) {
        if (!canBeTaken(entity)) {
            return;
        }
        if (entity instanceof LivingEntity) {
            entity.stopRiding();
            entity.hurt(level.damageSources().source(SWALLOWED), Float.MAX_VALUE);
        } else {
            entity.discard();
        }
    }

    public static void onDrops(LivingDropsEvent event) {
        if (event.getSource().is(SWALLOWED)) {
            event.setCanceled(true);
        }
    }

    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        DamageSource source = event.getEntity().getLastDamageSource();
        if (source != null && source.is(SWALLOWED)) {
            event.setCanceled(true);
        }
    }

    /** Raises anything the returning sand would bury. */
    private void liftBuried(ServerLevel level) {
        for (Entity entity : level.getEntities(this, reach(shape()), entity -> entity.isAlive() && !entity.isSpectator())) {
            Column column = columns.get(ChunkPos.asLong(entity.getBlockX(), entity.getBlockZ()));
            if (column != null && column.cleared && entity.getY() < column.surface() - 0.01
                    && entity.getY() > column.surface() - shape().fullDepth() - 8) {
                entity.teleportTo(entity.getX(), column.surface(), entity.getZ());
            }
        }
    }

    /** Players move themselves, so their own game has to do the pulling. */
    private void pullLocalPlayer(SinkholeShape shape) {
        for (Player player : level().players()) {
            if (player.isLocalPlayer() && canBeTaken(player) && !player.isPassenger() && !player.isFallFlying()) {
                pull(player, shape);
            }
        }
    }

    /** Drags towards the middle. Near the rim a sprinting player still wins; further in the sand does. */
    private void pull(Entity entity, SinkholeShape shape) {
        Vec3 way = position().subtract(entity.position()).multiply(1, 0, 1);
        double distance = way.length();
        double sunk = shape.sunk(time);
        if (distance < 0.5 || distance >= shape.radius() || sunk <= 0 || time >= shape.closeAt() || entity.getY() > getY() + shape.depth() * 0.5 + 2) {
            return;
        }
        double inside = 1 - distance / shape.radius();
        double strength = sunk * (0.015 + 0.075 * inside);
        // Slightly sideways as well, so everything circles in.
        Vec3 inward = way.scale(1 / distance);
        entity.setDeltaMovement(entity.getDeltaMovement().add(
                (inward.x + inward.z * 0.25) * strength, 0, (inward.z - inward.x * 0.25) * strength));
    }

    private void spray(SinkholeShape shape) {
        if (time > shape.end() - 10) {
            return;
        }
        var sand = new BlockParticleOption(ParticleTypes.BLOCK, ArrakisBlocks.DUNE_SAND.get().defaultBlockState());
        boolean rising = time > shape.escape() && time < shape.openAt();
        int count = Mth.ceil(shape.radius() * (time < shape.trembleEnd() ? 0.25 : rising ? 1.6 : 0.8));
        for (int i = 0; i < count; i++) {
            double distance = rising ? shape.shaftRadius() * (0.9 + random.nextDouble() * 0.4) : shape.radius() * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2;
            double x = getX() + Math.cos(angle) * distance;
            double z = getZ() + Math.sin(angle) * distance;
            double y = WormTerrain.height(level(), x, z) + 0.1;
            double speed = time < shape.trembleEnd() ? 0 : 0.18;
            // Streams inwards and around, like the arms of sand turning in the bowl.
            level().addParticle(sand, true, x, y, z, (-Math.cos(angle) - Math.sin(angle)) * speed, rising ? 0.14 : 0.08,
                    (-Math.sin(angle) + Math.cos(angle)) * speed);
            if (i % 3 == 0 && time >= shape.trembleEnd()) {
                level().addParticle(new SandHazeOptions((float) (1.5 + shape.radius() * 0.18), 30 + random.nextInt(35)), true,
                        x, y + 0.3, z, -Math.cos(angle) * 0.02, 0.03, -Math.sin(angle) * 0.02);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
            restoreAll(level);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        List<BlockState> palette = new ArrayList<>();
        var data = new IntArrayList();
        for (Column column : columns.values()) {
            if (column.taken.isEmpty()) {
                continue;
            }
            // Column, then runs of the same block: how many, and which.
            data.add(column.x);
            data.add(column.z);
            data.add(column.top);
            int runs = data.size();
            data.add(0);
            BlockState last = null;
            for (BlockState state : column.taken) {
                if (state == last) {
                    data.set(data.size() - 2, data.getInt(data.size() - 2) + 1);
                    continue;
                }
                last = state;
                int id = palette.indexOf(state);
                if (id < 0) {
                    id = palette.size();
                    palette.add(state);
                }
                data.set(runs, data.getInt(runs) + 1);
                data.add(1);
                data.add(id);
            }
        }
        var states = new ListTag();
        palette.forEach(state -> states.add(NbtUtils.writeBlockState(state)));
        tag.putString("Age", age().getSerializedName());
        tag.putInt("Time", time);
        tag.put("Palette", states);
        tag.putIntArray("Taken", data.toIntArray());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        for (WormAge age : WormAge.values()) {
            if (age.getSerializedName().equals(tag.getString("Age"))) {
                entityData.set(AGE, age.ordinal());
            }
        }
        List<BlockState> palette = new ArrayList<>();
        for (Tag state : tag.getList("Palette", Tag.TAG_COMPOUND)) {
            palette.add(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), (CompoundTag) state));
        }
        columns.clear();
        int[] data = tag.getIntArray("Taken");
        for (int i = 0; i < data.length; ) {
            int x = data[i++];
            int z = data[i++];
            int top = data[i++];
            double distance = Math.hypot(x + 0.5 - getX(), z + 0.5 - getZ());
            Column column = new Column(x, z, top, distance, 0);
            column.cleared = true;
            for (int run = data[i++]; run > 0; run--) {
                int count = data[i++];
                BlockState state = palette.get(data[i++]);
                for (int n = 0; n < count; n++) {
                    column.taken.add(state);
                }
            }
            column.limit = column.taken.size();
            columns.put(ChunkPos.asLong(x, z), column);
        }
        // The worm is gone after a reload. All that is left to do is heal.
        time = Math.max(tag.getInt("Time"), shape().healAt());
        entityData.set(TIME, time);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        SinkholeShape shape = shape();
        return getBoundingBox().inflate(shape.radius() + 2, shape.fullDepth(), shape.radius() + 2);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }
}
