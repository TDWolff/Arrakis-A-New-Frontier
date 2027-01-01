package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.storm.StormHarm;
import io.github.tdwolff.arrakis.tent.Stilltent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Makes players thirsty on dry worlds, faster the hotter they are, and kills them if they run out of water. */
public final class Thirst {
    /** Dimensions where players get thirsty. */
    public static final TagKey<DimensionType> DRY = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("dry"));
    public static final ResourceKey<DamageType> THIRST = ResourceKey.create(Registries.DAMAGE_TYPE, Arrakis.id("thirst"));

    /** On by default. It only matters in dry dimensions, so other worlds never notice it. */
    public static GameRules.Key<GameRules.BooleanValue> rule;

    private static final int DAMAGE_TICKS = 40;
    private static final float DAMAGE = 1;
    /** Cooling from one drink. */
    private static final double DRINK_COOLS = 0.1;
    /** How far away something can stand and still cast its shadow on a player. */
    private static final double SHADOW_REACH = 96;
    /** Above this share of its full height the sun is at its strongest. Lower down it heats more slowly. */
    private static final double HIGH_SUN = 0.7;
    private static final int SUN_CHECK_TICKS = 5;

    private Thirst() {}

    public static void registerRule() {
        rule = GameRules.register("arrakisThirst", GameRules.Category.PLAYER, GameRules.BooleanValue.create(true));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        if (level.isClientSide) {
            return;
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        boolean active = level.getGameRules().getBoolean(rule) && level.dimensionTypeRegistration().is(DRY)
                && level.getDifficulty() != Difficulty.PEACEFUL && !player.isCreative() && !player.isSpectator() && player.isAlive()
                && !Characters.isAsking(player);
        boolean changed = active != data.active;
        data.active = active;
        if (!active) {
            data.setHeat(0);
        }
        if (active) {
            changed |= tick(player, data);
        }
        if (changed) {
            player.syncData(ArrakisAttachments.THIRST);
        }
    }

    /** Uses water for one tick of a player who gets thirsty here, and hurts a player who has none left. Returns whether the bar changed. */
    public static boolean tick(Player player, ThirstData data) {
        data.active = true;
        Level level = player.level();
        Stilltent tent = Stilltent.around(player);
        boolean onSand = level.getBlockState(player.getOnPos()).is(BlockTags.SAND);
        if (tent != null || player.tickCount % SUN_CHECK_TICKS == 0) {
            // Hardly any sun gets through a storm.
            data.sunlight = tent != null || Sandstorms.isFierce(level, player.getX(), player.getZ()) ? 0 : sunlight(level, player.getEyePosition(), level.getTimeOfDay(1));
        }
        Character character = Characters.of(player);
        double heatChange = heatChange(player.isSprinting(), data.sunlight, onSand);
        if (character != null && heatChange > 0) {
            heatChange *= character.heatGain();
        }
        boolean changed = data.setHeat(data.heat() + heatChange);
        double rate = rate(player.isSprinting(), data.sunlight, data.heat()) * (StormHarm.isExposed(player) ? StormHarm.THIRST : 1);
        double lost = rate * (character == null ? 1 : character.waterUse()) * ThirstData.FULL / ArrakisConfig.WATER_TICKS.get();
        double share = StillsuitItem.caught(player);
        // Someone who has run dry has nothing left to catch.
        if (share > 0 && data.water() > 0) {
            int caught = data.catchWater(lost * share);
            if (caught > 0) {
                StillsuitItem.collect(player, caught);
            }
        }
        if (tent != null && data.water() > 0) {
            tent.catchWater(lost * (1 - share));
        }
        changed |= data.use(lost);
        if (data.water() > 0) {
            data.dryTicks = 0;
        } else if (data.dryTicks++ % DAMAGE_TICKS == 0) {
            player.hurt(level.damageSources().source(THIRST), DAMAGE);
        }
        return changed;
    }

    /**
     * How strongly the sun shines on a place, from 0 in any shadow or at night to 1 under a high sun. Looks along the line
     * to the sun, so walls, cliffs and overhangs shade whatever is behind them. Glass lets it through.
     *
     * @param timeOfDay where the sun is, as from {@link Level#getTimeOfDay}: 0 overhead, 0.25 setting, 0.75 rising
     */
    public static double sunlight(Level level, Vec3 eye, float timeOfDay) {
        double angle = timeOfDay * Math.PI * 2;
        double height = Math.cos(angle);
        if (height <= 0) {
            return 0;
        }
        Vec3 sun = new Vec3(-Math.sin(angle), height, 0);
        double reach = SHADOW_REACH;
        // Never loads land just to see whether it casts a shadow.
        while (reach > 1 && !level.hasChunkAt(BlockPos.containing(eye.add(sun.scale(reach))))) {
            reach /= 2;
        }
        var line = new ClipContext(eye, eye.add(sun.scale(reach)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty());
        return level.clip(line).getType() == HitResult.Type.MISS ? Math.min(1, height / HIGH_SUN) : 0;
    }

    /** How much hotter or cooler a player gets in one tick. Standing in the sun is enough to heat them up. */
    public static double heatChange(boolean sprinting, double sunlight, boolean onSand) {
        if (sunlight <= 0) {
            return -1.0 / ArrakisConfig.COOL_TICKS.get();
        }
        return sunlight * (onSand ? 1 : 0.5) * (sprinting ? 1.5 : 1) / ArrakisConfig.HEAT_TICKS.get();
    }

    /** How fast water is used, where 1 is taking it easy in the sun while still cool. Grows exponentially with heat. */
    public static double rate(boolean sprinting, double sunlight, double heat) {
        double rate = Math.pow(ArrakisConfig.HEAT_DRAIN.get(), heat) * (sunlight > 0 ? 1 : 0.75);
        return sprinting ? rate + 1 : rate;
    }

    /** Wounds don't heal without water. Otherwise a full stomach would outpace the damage. */
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof Player player && player.getData(ArrakisAttachments.THIRST).isDry()) {
            event.setCanceled(true);
        }
    }

    public static boolean canDrink(Player player) {
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        return data.active() && data.water() < ThirstData.FULL;
    }

    /** Restores water and cools the player a little. */
    public static void drink(Player player, int amount) {
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        data.setHeat(data.heat() - DRINK_COOLS);
        setWater(player, data.water() + amount);
    }

    /** Water from food. It doesn't cool, and is too little to forget what is already used up. */
    public static void moisten(Player player, int amount) {
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        if (data.active()) {
            data.add(amount);
            player.syncData(ArrakisAttachments.THIRST);
        }
    }

    public static void setHeat(Player player, double heat) {
        player.getData(ArrakisAttachments.THIRST).setHeat(heat);
        player.syncData(ArrakisAttachments.THIRST);
    }

    public static void setWater(Player player, int amount) {
        player.getData(ArrakisAttachments.THIRST).setWater(amount);
        player.syncData(ArrakisAttachments.THIRST);
    }
}
