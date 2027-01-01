package io.github.tdwolff.arrakis.tent;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;

/**
 * A tent for one that catches the water its owner loses. Someone inside rides it, so that it can stand at any angle, and
 * can sleep through the night in it. It keeps off the sun and the sand, but no worm.
 */
public final class Stilltent extends Entity {
    private static final EntityDataAccessor<Integer> WATER = SynchedEntityData.defineId(Stilltent.class, EntityDataSerializers.INT);

    /** Half drops that fit in the strap. */
    public static final int CAPACITY = 12;
    /** Share of the water someone inside loses that it catches, after any suit has had its part. */
    public static final double CATCHES = 0.9;
    /** How high the eyes of someone inside are, and how far back they sit, in blocks. */
    private static final double EYES = 0.85;
    private static final double SEAT = -0.45;
    /** A moment after sitting down, or Minecraft's own message would hide the one that says what to press. */
    private static final int HINT_TICKS = 10;
    private static final double GRAVITY = 0.04;
    /** How far out to let someone out, in front or behind, and to the sides. */
    private static final double LENGTHWAYS = 2.3;
    private static final double SIDEWAYS = 1.7;

    /** Parts of a half drop caught so far. */
    private double caught;
    private int seated;
    private boolean wasNight;
    /** Whoever is asleep in it. Minecraft makes them get off to lie down. */
    private Player sleeper;

    public Stilltent(EntityType<? extends Stilltent> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WATER, 0);
    }

    public int water() {
        return entityData.get(WATER);
    }

    /** The tent a player sits or sleeps in, or null. */
    public static Stilltent around(Player player) {
        if (player.getVehicle() instanceof Stilltent tent) {
            return tent;
        }
        return player.getSleepingPos().flatMap(pos -> player.level().getEntitiesOfClass(Stilltent.class, player.getBoundingBox().inflate(1),
                tent -> tent.blockPosition().equals(pos)).stream().findFirst()).orElse(null);
    }

    private boolean isTaken() {
        return !getPassengers().isEmpty() || sleeper != null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity() && !onGround()) {
            setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
        }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(onGround() ? 0.5 : 0.98));
        if (level().isClientSide) {
            return;
        }
        if (sleeper != null && !sleeper.isSleeping()) {
            // Waking up is not the same as leaving.
            Player woken = sleeper;
            sleeper = null;
            if (woken.isAlive() && !woken.isRemoved() && woken.level() == level() && woken.distanceToSqr(this) < 16) {
                woken.startRiding(this, true);
            }
        }
        if (!(getFirstPassenger() instanceof Player player)) {
            seated = 0;
            return;
        }
        boolean night = !level().isDay();
        if (++seated == HINT_TICKS || seated > HINT_TICKS && night && !wasNight) {
            player.displayClientMessage(night ? Component.translatable("arrakis.stilltent.night", Component.keybind("key.jump"), Component.keybind("key.sneak"))
                    : Component.translatable("arrakis.stilltent.day", Component.keybind("key.arrakis.sip"), Component.keybind("key.sneak")), true);
        }
        wasNight = night;
    }

    /** Lets whoever sits inside sleep, if it is night. It never becomes the place they come back to when they die. */
    public void sleep(ServerPlayer player) {
        if (player.getVehicle() != this) {
            return;
        }
        if (level().isDay()) {
            player.displayClientMessage(Player.BedSleepingProblem.NOT_POSSIBLE_NOW.getMessage(), true);
            return;
        }
        // There is no bed here, and Minecraft only remembers beds.
        sleeper = player;
        player.startSleepInBed(blockPosition());
        if (!player.isSleeping()) {
            sleeper = null;
        }
    }

    /** Minecraft wakes anyone who isn't in a bed. A tent will do, too. */
    public static void onContinueSleeping(CanContinueSleepingEvent event) {
        if (event.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_HERE && event.getEntity() instanceof Player player && around(player) != null) {
            event.setContinueSleeping(true);
        }
    }

    /** Catches water that someone inside has lost, in half drops. What doesn't fit is gone. */
    public void catchWater(double lost) {
        caught += lost * CATCHES;
        int whole = (int) caught;
        caught -= whole;
        if (whole > 0) {
            entityData.set(WATER, Math.min(CAPACITY, water() + whole));
        }
    }

    /** Lets someone inside drink what it has saved. Returns how many half drops that was. */
    public static int sip(Player player) {
        Stilltent tent = around(player);
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        if (tent == null || !data.active()) {
            return 0;
        }
        int amount = Math.min(tent.water(), ThirstData.FULL - data.water());
        if (amount > 0) {
            tent.entityData.set(WATER, tent.water() - amount);
            Thirst.moisten(player, amount);
        }
        return amount;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (isTaken()) {
            if (!level().isClientSide) {
                player.displayClientMessage(Component.translatable("arrakis.stilltent.taken"), true);
            }
        } else if (!level().isClientSide) {
            if (player.isSecondaryUseActive()) {
                pack(player);
            } else {
                player.setYRot(getYRot());
                player.startRiding(this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Folds it up. The water in it runs out into the sand. */
    private void pack(Player player) {
        playSound(SoundEvents.WOOL_BREAK, 1, 0.8F);
        discard();
        if (!player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(ArrakisBlocks.STILLTENT.toStack());
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(source) || !(source.getEntity() instanceof Player player) || isTaken()) {
            return false;
        }
        playSound(SoundEvents.WOOL_BREAK, 1, 0.8F);
        discard();
        if (!player.hasInfiniteMaterials()) {
            spawnAtLocation(ArrakisBlocks.STILLTENT);
        }
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && getPassengers().isEmpty() && (sleeper == null || sleeper == passenger);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction mover) {
        Vec3 seat = position().add(ahead(0).scale(SEAT));
        // Measured from the eyes. Whoever is inside is never drawn, so it doesn't matter where the rest of them is.
        mover.accept(passenger, seat.x, seat.y + EYES - passenger.getEyeHeight(), seat.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (int turn : new int[] {0, 90, -90, 180}) {
            Vec3 out = position().add(ahead(turn).scale(turn % 180 == 0 ? LENGTHWAYS : SIDEWAYS));
            for (int up : new int[] {0, 1, -1}) {
                BlockPos pos = BlockPos.containing(out.x, getY() + 0.1 + up, out.z);
                double floor = level().getBlockFloorHeight(pos);
                if (DismountHelper.isBlockFloorValid(floor)) {
                    Vec3 place = new Vec3(out.x, pos.getY() + floor, out.z);
                    if (DismountHelper.canDismountTo(level(), passenger, passenger.getLocalBoundsForPose(Pose.STANDING).move(place))) {
                        return place;
                    }
                }
            }
        }
        return new Vec3(getX(), getBoundingBox().maxY, getZ());
    }

    private Vec3 ahead(float turn) {
        double yaw = (getYRot() + turn) * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** The shell is longer than the box that Minecraft knows it by. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return ArrakisBlocks.STILLTENT.toStack();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(WATER, Mth.clamp(tag.getInt("Water"), 0, CAPACITY));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Water", water());
    }
}
