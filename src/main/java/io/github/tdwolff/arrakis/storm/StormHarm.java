package io.github.tdwolff.arrakis.storm;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Flying sand cuts whoever stands in it without shelter or a sealed stillsuit. */
public final class StormHarm {
    public static final ResourceKey<DamageType> SAND = ResourceKey.create(Registries.DAMAGE_TYPE, Arrakis.id("sandstorm"));
    /** How many times faster water runs out in the open. */
    public static final double THIRST = 3;

    private static final int CHECK_TICKS = 10;
    private static final int DAMAGE_TICKS = 80;
    private static final float DAMAGE = 1;

    /** How many ticks each player has been out in the storm. */
    private static final Map<Player, Integer> EXPOSED = new WeakHashMap<>();

    private StormHarm() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % CHECK_TICKS != 0) {
            return;
        }
        if (!isOutIn(player)) {
            EXPOSED.remove(player);
            return;
        }
        int ticks = EXPOSED.merge(player, CHECK_TICKS, Integer::sum);
        if (ticks % DAMAGE_TICKS == 0 && player.level().getDifficulty() != Difficulty.PEACEFUL && !StillsuitItem.isSealedStillsuit(player)) {
            player.hurt(player.level().damageSources().source(SAND), DAMAGE);
        }
    }

    /** Whether the storm has hold of a player, as of the last look. */
    public static boolean isExposed(Player player) {
        return EXPOSED.containsKey(player);
    }

    private static boolean isOutIn(Player player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive() || Characters.isAsking(player) || Stilltent.around(player) != null) {
            return false;
        }
        return Sandstorms.isFierce(player.level(), player.getX(), player.getZ())
                && !Sandstorms.isSheltered(player.level(), Sandstorms.in(player.level()), player.getEyePosition());
    }
}
