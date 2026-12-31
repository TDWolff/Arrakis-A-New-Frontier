package io.github.tdwolff.arrakis.nature;

import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.worm.WormHearing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A small hopping animal that keeps out of the sun, and out of reach. */
public class DesertMouse extends PathfinderMob {
    private static final double STROLL = 0.8;
    private static final double HURRY = 1.2;
    /** Just slower than a sprinting player. */
    private static final double FLEE = 1.4;
    private static final float WARY = 8;
    /** Someone sneaking gets this close before it notices. */
    private static final double SNEAK_UP = 2.5;
    /** A Bene Gesserit gets this close without sneaking. */
    private static final double SOFT_STEP = 4.5;
    private static final int CHECK_TICKS = 20;
    /** Checks in the sun before a mouse with nowhere to hide digs itself in. */
    private static final int BURROW_AFTER = 20;

    private int sunnyChecks;

    public DesertMouse(EntityType<? extends DesertMouse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 3).add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    /** On sand or rock, at night or in the shade. */
    public static boolean canSpawn(EntityType<DesertMouse> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        return (ground.is(BlockTags.SAND) || ground.is(WormHearing.WORM_PROOF)) && isShaded(level.getLevel(), Vec3.atBottomCenterOf(pos))
                && !Sandstorms.isFierce(level.getLevel(), pos.getX(), pos.getZ());
    }

    private static boolean isShaded(Level level, Vec3 feet) {
        return Thirst.sunlight(level, feet.add(0, 0.3, 0), level.getTimeOfDay(1)) == 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new PanicGoal(this, FLEE));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, WARY, HURRY, FLEE, this::isWaryOf));
        goalSelector.addGoal(3, new SeekShadeGoal());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, STROLL));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, WARY));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private boolean isWaryOf(LivingEntity entity) {
        if (!EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)) {
            return false;
        }
        boolean softStep = entity instanceof Player player && Characters.of(player) instanceof Character character
                && character.background() == Background.BENE_GESSERIT;
        double noticed = entity.isCrouching() ? SNEAK_UP : softStep ? SOFT_STEP : WARY;
        return distanceToSqr(entity) < noticed * noticed;
    }

    /** Mice placed on purpose stay. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData group) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND || reason == MobSpawnType.DISPENSER) {
            setPersistenceRequired();
        }
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % CHECK_TICKS == 0) {
            sunnyChecks = isShaded(level(), position()) ? 0 : sunnyChecks + 1;
            Sandstorm storm = Sandstorms.in(level());
            boolean blown = storm != null && Sandstorms.isFierce(level(), getX(), getZ()) && !Sandstorms.isSheltered(level(), storm, getEyePosition());
            if ((blown || sunnyChecks > BURROW_AFTER) && onGround() && !isPersistenceRequired() && !hasCustomName()) {
                burrow((ServerLevel) level());
            }
        }
    }

    private void burrow(ServerLevel level) {
        BlockState ground = level.getBlockState(getOnPos());
        if (ground.is(BlockTags.SAND)) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 24, 0.2, 0.1, 0.2, 0.05);
            playSound(SoundEvents.SAND_BREAK, 0.6F, 1.3F);
            discard();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RABBIT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RABBIT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RABBIT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.5F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(state.getSoundType(level(), pos, this).getStepSound(), 0.05F, 1.5F);
    }

    /** Runs for the nearest shadow it can find when the sun is on it. */
    private final class SeekShadeGoal extends Goal {
        private static final int TRIES = 10;
        private static final int REACH = 14;

        private Vec3 shade;

        SeekShadeGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (random.nextInt(reducedTickDelay(CHECK_TICKS)) != 0 || isShaded(level(), position())) {
                return false;
            }
            shade = null;
            for (int i = 0; i < TRIES; i++) {
                Vec3 place = LandRandomPos.getPos(DesertMouse.this, REACH, 5);
                if (place != null && isShaded(level(), place) && (shade == null || distanceToSqr(place) < distanceToSqr(shade))) {
                    shade = place;
                }
            }
            return shade != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !getNavigation().isDone();
        }

        @Override
        public void start() {
            getNavigation().moveTo(shade.x, shade.y, shade.z, HURRY);
        }
    }
}
