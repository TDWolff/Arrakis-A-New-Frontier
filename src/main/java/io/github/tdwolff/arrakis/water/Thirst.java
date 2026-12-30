package io.github.tdwolff.arrakis.water;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.ArrakisConfig;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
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
    private static final int DAY = 24000;
    /** Cooling from one drink. */
    private static final double DRINK_COOLS = 0.1;
    private static final int HOT_FROM = 3000;
    private static final int HOT_UNTIL = 9000;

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
                && level.getDifficulty() != Difficulty.PEACEFUL && !player.isCreative() && !player.isSpectator() && player.isAlive();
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
        BlockPos pos = player.blockPosition();
        Level level = player.level();
        boolean onSand = level.getBlockState(player.getOnPos()).is(BlockTags.SAND);
        boolean openSky = level.canSeeSky(pos);
        boolean changed = data.setHeat(data.heat() + heatChange(player.isSprinting(), openSky, onSand, level.getDayTime()));
        double rate = rate(player.isSprinting(), openSky, level.getDayTime(), data.heat());
        double lost = rate * ThirstData.FULL / ArrakisConfig.WATER_TICKS.get();
        double share = StillsuitItem.caught(player);
        // Someone who has run dry has nothing left to catch.
        if (share > 0 && data.water() > 0) {
            int caught = data.catchWater(lost * share);
            if (caught > 0) {
                StillsuitItem.collect(player, caught);
            }
        }
        changed |= data.use(lost);
        if (data.water() > 0) {
            data.dryTicks = 0;
        } else if (data.dryTicks++ % DAMAGE_TICKS == 0) {
            player.hurt(level.damageSources().source(THIRST), DAMAGE);
        }
        return changed;
    }

    /** How much hotter or cooler a player gets in one tick. Only direct midday sun heats them up. */
    public static double heatChange(boolean sprinting, boolean openSky, boolean onSand, long dayTime) {
        long time = Math.floorMod(dayTime, DAY);
        if (!openSky || time < HOT_FROM || time >= HOT_UNTIL) {
            return -1.0 / ArrakisConfig.COOL_TICKS.get();
        }
        return (onSand ? 1 : 0.5) * (sprinting ? 1.5 : 1) / ArrakisConfig.HEAT_TICKS.get();
    }

    /** How fast water is used, where 1 is taking it easy in the open while cool. Grows exponentially with heat. */
    public static double rate(boolean sprinting, boolean openSky, long dayTime, double heat) {
        long time = Math.floorMod(dayTime, DAY);
        boolean night = time >= DewCollectorBlockEntity.DUSK && time < DewCollectorBlockEntity.DAWN;
        double rate = Math.pow(ArrakisConfig.HEAT_DRAIN.get(), heat) * (night || !openSky ? 0.75 : 1);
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

    public static void setHeat(Player player, double heat) {
        player.getData(ArrakisAttachments.THIRST).setHeat(heat);
        player.syncData(ArrakisAttachments.THIRST);
    }

    public static void setWater(Player player, int amount) {
        player.getData(ArrakisAttachments.THIRST).setWater(amount);
        player.syncData(ArrakisAttachments.THIRST);
    }
}
