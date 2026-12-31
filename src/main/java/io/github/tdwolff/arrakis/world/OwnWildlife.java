package io.github.tdwolff.arrakis.world;

import io.github.tdwolff.arrakis.Arrakis;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;

/**
 * Minecraft sends phantoms after anyone who hasn't slept, whatever lives in a biome. Pillager patrols and wandering traders
 * come the same way, but biome tags are enough to keep those out.
 */
public final class OwnWildlife {
    /** Dimensions where nothing of Minecraft's turns up uninvited. */
    public static final TagKey<DimensionType> OWN_WILDLIFE = TagKey.create(Registries.DIMENSION_TYPE, Arrakis.id("own_wildlife"));

    private OwnWildlife() {}

    public static void onPhantoms(PlayerSpawnPhantomsEvent event) {
        if (event.getEntity().level().dimensionTypeRegistration().is(OWN_WILDLIFE)) {
            event.setResult(PlayerSpawnPhantomsEvent.Result.DENY);
        }
    }
}
