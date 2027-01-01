package io.github.tdwolff.arrakis.spice;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Nobody survives standing on a spice blow, but what they carried does, if it can be found again. */
public final class BlowHarm {
    public static final ResourceKey<DamageType> BLOWN = ResourceKey.create(Registries.DAMAGE_TYPE, Arrakis.id("spice_blow"));
    /** How far up and down it reaches. */
    private static final int HEIGHT = 40;
    private static final int DEPTH = 12;

    private BlowHarm() {}

    public static void strike(ServerLevel level, SpiceBlow blow) {
        int ground = WormTerrain.height(level, blow.x(), blow.z());
        var area = new AABB(blow.x() - blow.radius(), ground - DEPTH, blow.z() - blow.radius(),
                blow.x() + blow.radius() + 1, ground + HEIGHT, blow.z() + blow.radius() + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, victim -> blow.reaches(victim.getX(), victim.getZ()))) {
            victim.hurt(level.damageSources().source(BLOWN), Float.MAX_VALUE);
        }
    }

    /** Flings everything they drop in all directions. */
    public static void onDrops(LivingDropsEvent event) {
        if (!event.getSource().is(BLOWN)) {
            return;
        }
        var random = event.getEntity().getRandom();
        for (ItemEntity item : event.getDrops()) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = 0.15 + random.nextDouble() * 0.5;
            item.setDeltaMovement(Math.cos(angle) * out, 0.5 + random.nextDouble() * 0.6, Math.sin(angle) * out);
        }
    }
}
