package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.spice.SpiceFields;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/** Turns players' movement on sand into noise that worms can hear. */
public final class WormHearing {
    public static final TagKey<DimensionType> WORM_TERRITORY =
            TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("worm_territory"));
    public static final TagKey<Block> CARRIES_VIBRATIONS =
            TagKey.create(Registries.BLOCK, Arrakis.id("carries_vibrations"));
    public static final TagKey<Block> WORM_PROOF = TagKey.create(Registries.BLOCK, Arrakis.id("worm_proof"));

    /** How far down footsteps carry through floors built on the sand. */
    private static final int FLOOR_DEPTH = 8;
    /** Layers of rock needed to deaden footsteps and keep worms out. */
    static final int SAFE_ROCK = 2;
    /** Moving further than this in one tick is a teleport, not footsteps. */
    private static final double TELEPORT = 8;
    private static final double TICKS_PER_SECOND = 20;

    private WormHearing() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !player.level().dimensionTypeRegistration().is(WORM_TERRITORY)) {
            return;
        }
        listen(player);
        WormNoise noise = player.getData(ArrakisAttachments.WORM_NOISE);
        if (noise.level() > 0 && (SafeZones.covers((ServerLevel) player.level(), player.getX(), player.getZ())
                || Sandstorms.isFierce(player.level(), player.getX(), player.getZ()))) {
            // Nothing carries from a wreck, or through a storm. Even a worm already on its way loses them.
            noise.silence();
        }
        List<WormEntity> passing = noise.level() < WormNoise.FIRST_CHANCE ? List.of() : PassingWorms.inEarshot((ServerLevel) player.level(), player);
        if (!passing.isEmpty()) {
            noise.draw(passing.getFirst());
        }
        int chance = noise.newChance();
        if (chance > 0 && player.getRandom().nextDouble() < chanceAt(chance, noise.isDrawn())) {
            noise.hear();
        }
        PassingWorms.react((ServerLevel) player.level(), player, passing);
        if (noise.heard()) {
            WormSpawner.onHeard((ServerLevel) player.level(), player);
        }
        if (noise.hasNews()) {
            player.syncData(ArrakisAttachments.WORM_NOISE);
        }
        if (noise.showReadout) {
            player.displayClientMessage(readout(noise), true);
        }
    }

    /** How likely a worm hears a player at one of the chances in {@link WormNoise}. */
    public static double chanceAt(int noise, boolean drawn) {
        double chance = (noise >= WormNoise.SECOND_CHANCE ? ArrakisConfig.CHANCE_AT_75 : ArrakisConfig.CHANCE_AT_50).get();
        return chance * (drawn ? PassingWorms.WARY : 1);
    }

    /** Updates a player's noise for one tick. */
    public static void listen(Player player) {
        WormNoise noise = player.getData(ArrakisAttachments.WORM_NOISE);
        Vec3 position = player.position();
        double distance = noise.lastPosition == null ? 0 : position.subtract(noise.lastPosition).horizontalDistance();
        noise.lastPosition = position;

        Entity walker = player.getRootVehicle();
        if (player.isCreative() || player.isSpectator() || player.isFallFlying() || Characters.isAsking(player)) {
            noise.onSand = false;
        } else if (walker.onGround()) {
            // In mid-jump the last footing still counts, so hopping is no quieter than running.
            noise.onSand = isHeardThrough(walker.level(), walker.getOnPos());
        }

        double made = noise.onSand && distance < TELEPORT ? distance * loudness(player) : 0;
        double fade = noise.onSand ? ArrakisConfig.FADE_ON_SAND.get() : ArrakisConfig.FADE_OFF_SAND.get();
        if (made > fade / TICKS_PER_SECOND) {
            noise.heardAt = position;
        }
        noise.make(made * TICKS_PER_SECOND);
        noise.change(made - fade / TICKS_PER_SECOND);
    }

    /** Digging up spice can be heard too, unlike digging anything else. */
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (event.getState().is(SpiceBlocks.SPICE_SAND) && !player.level().isClientSide && !player.isCreative()
                && player.level().dimensionTypeRegistration().is(WORM_TERRITORY)) {
            dig(player, event.getPos());
        }
    }

    /** Adds the noise of one block of spice being dug up. */
    public static void dig(Player player, BlockPos pos) {
        WormNoise noise = player.getData(ArrakisAttachments.WORM_NOISE);
        noise.heardAt = pos.getCenter();
        noise.change(ArrakisConfig.SPICE_DIG_NOISE.get());
    }

    private static double loudness(Player player) {
        Character character = Characters.of(player);
        return stepNoise(player) * ground(player) * (character == null ? 1 : character.noise());
    }

    /** How much louder steps are on what someone walks on. */
    private static double ground(Player player) {
        Entity walker = player.getRootVehicle();
        BlockPos floor = walker.getOnPos();
        if (walker.level().getBlockState(floor).is(ArrakisBlocks.DRUM_SAND)) {
            return (player.isShiftKeyDown() && walker == player ? ArrakisConfig.DRUM_SNEAK_NOISE : ArrakisConfig.DRUM_NOISE).get();
        }
        return walker.level() instanceof ServerLevel level && level.getBlockState(floor).is(SpiceBlocks.SPICE_SAND)
                && SpiceFields.drawsWorms(level, floor) ? ArrakisConfig.SPICE_NOISE.get() : 1;
    }

    private static double stepNoise(Player player) {
        if (player.isPassenger() || player.isSprinting()) {
            return ArrakisConfig.SPRINT_NOISE.get();
        }
        return player.isShiftKeyDown() ? ArrakisConfig.SNEAK_NOISE.get() : ArrakisConfig.WALK_NOISE.get();
    }

    /** Whether steps on this block reach the sand, directly or through a floor lying on it. Thick rock deadens them. */
    static boolean isHeardThrough(Level level, BlockPos floor) {
        var pos = floor.mutable();
        int rock = 0;
        for (int i = 0; i < FLOOR_DEPTH; i++) {
            var state = level.getBlockState(pos);
            if (state.is(CARRIES_VIBRATIONS)) {
                return true;
            }
            if (state.isAir() || state.is(WORM_PROOF) && ++rock >= SAFE_ROCK) {
                return false;
            }
            pos.move(0, -1, 0);
        }
        return false;
    }

    private static Component readout(WormNoise noise) {
        String state = noise.heard() ? "heard" : noise.onSand ? "sand" : "quiet";
        return Component.translatable("arrakis.noise." + state, Math.round(noise.level()))
                .withStyle(noise.heard() ? ChatFormatting.RED : noise.onSand ? ChatFormatting.GOLD : ChatFormatting.GREEN);
    }
}
