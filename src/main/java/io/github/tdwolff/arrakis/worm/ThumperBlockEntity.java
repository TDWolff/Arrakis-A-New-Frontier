package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Counts down the winding. The server and each player's game run the same countdown, so only winding is sent. */
public class ThumperBlockEntity extends BlockEntity {
    /** Ticks between thumps. A turn is a whole number of them, so the count alone says where the top half is. */
    public static final int BEAT = 30;
    public static final int TURN = 10 * BEAT;
    public static final int MAX_TURNS = 4;

    /** Within a beat, the top climbs until here, then drops and lands here. */
    private static final int DROP = 24;
    private static final int LAND = 27;
    private static final int TWIST_TICKS = 8;
    private static final int TICKS_PER_SECOND = 20;

    private int left;
    /** Noise built up in the sand, as for a player. At its height it calls a worm. */
    private double noise;
    /** Client only. */
    private int twisting;

    public ThumperBlockEntity(BlockPos pos, BlockState state) {
        super(ArrakisBlocks.THUMPER_ENTITY.get(), pos, state);
    }

    /** Adds one turn. Returns false if there is no room for it. */
    public boolean wind() {
        if (left + TURN > MAX_TURNS * TURN) {
            return false;
        }
        left += TURN;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    public boolean isPounding() {
        return left > 0;
    }

    public int secondsLeft() {
        return Mth.ceil(left / (float) TICKS_PER_SECOND);
    }

    /** How far the top half is raised, from 0 to 1: a slow climb and a sudden drop. */
    public float lift(float partialTick) {
        if (left == 0) {
            return 0;
        }
        float time = beatTime() + partialTick;
        return time < DROP ? time / DROP : Math.max(0, 1 - Mth.square((time - DROP) / (LAND - DROP)));
    }

    /** How much of a quarter turn is left to make after winding, from 1 to 0. */
    public float twist(float partialTick) {
        return Math.max(0, twisting - partialTick) / TWIST_TICKS;
    }

    private int beatTime() {
        return Math.floorMod(-left, BEAT);
    }

    static void tick(Level level, BlockPos pos, BlockState state, ThumperBlockEntity thumper) {
        thumper.twisting = Math.max(0, thumper.twisting - 1);
        boolean pounding = thumper.isPounding();
        if (pounding) {
            thumper.left--;
        }
        boolean landed = pounding && thumper.beatTime() == LAND;
        if (level instanceof ServerLevel server) {
            thumper.serverTick(server, pounding, landed);
        } else if (landed) {
            thumper.spray();
        }
    }

    private void serverTick(ServerLevel level, boolean pounding, boolean landed) {
        if (!pounding && noise == 0) {
            return;
        }
        // It pounds beside a wreck and in a storm too, but nothing hears it.
        boolean unheard = SafeZones.covers(level, worldPosition.getX() + 0.5, worldPosition.getZ() + 0.5)
                || Sandstorms.isFierce(level, worldPosition.getX() + 0.5, worldPosition.getZ() + 0.5);
        double made = pounding && !unheard ? ArrakisConfig.THUMPER_NOISE.get() : 0;
        noise = Mth.clamp(noise + (made - ArrakisConfig.FADE_ON_SAND.get()) / TICKS_PER_SECOND, 0, WormNoise.MAX);
        setChanged();
        if (pounding && beatTime() == DROP) {
            // The recording opens with a breath of suction as the top is pulled down. The boom comes three ticks in, as it lands.
            level.playSound(null, worldPosition, ArrakisEntities.THUMPER_THUMP.get(), SoundSource.BLOCKS, 3, 1);
        }
        if (landed && !unheard && level.dimensionTypeRegistration().is(WormHearing.WORM_TERRITORY)) {
            WormSpawner.onThump(level, worldPosition, noise >= WormNoise.MAX);
        }
        if (pounding && left == 0) {
            level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1, 0.6F);
        }
    }

    /** A ring of dust rolling away from the spike. */
    private void spray() {
        var random = level.random;
        var sand = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(worldPosition.below()));
        for (int i = 0; i < 14; i++) {
            double angle = (i + random.nextDouble()) / 14 * Math.PI * 2;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            double speed = 0.05 + random.nextDouble() * 0.05;
            level.addParticle(new SandHazeOptions(0.3F + random.nextFloat() * 0.25F, 14 + random.nextInt(12)), worldPosition.getX() + 0.5 + x * 0.4,
                    worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5 + z * 0.4, x * speed, 0.015, z * speed);
            if (i % 2 == 0) {
                level.addParticle(sand, worldPosition.getX() + 0.5 + x * 0.4, worldPosition.getY() + 0.05,
                        worldPosition.getZ() + 0.5 + z * 0.4, x * 0.1, 0.12, z * 0.1);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Left", left);
        tag.putDouble("Noise", noise);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int before = left;
        left = Mth.clamp(tag.getInt("Left"), 0, MAX_TURNS * TURN);
        noise = tag.getDouble("Noise");
        if (left > before + TURN / 2) {
            twisting = TWIST_TICKS;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
