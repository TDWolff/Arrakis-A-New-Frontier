package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@Mod(value = Arrakis.MOD_ID, dist = Dist.CLIENT)
public final class ArrakisClient {
    public ArrakisClient(IEventBus modBus) {
        modBus.addListener(RegisterDimensionSpecialEffectsEvent.class,
                event -> event.register(Arrakis.id("arrakis"), new ArrakisSky()));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerEntityRenderer(ArrakisEntities.WORM.get(), WormRenderer::new);
            event.registerEntityRenderer(ArrakisEntities.SINKHOLE.get(), SinkholeRenderer::new);
        });
        modBus.addListener(RegisterParticleProvidersEvent.class,
                event -> event.registerSpriteSet(ArrakisEntities.SAND_HAZE.get(), sprites ->
                        (options, level, x, y, z, dx, dy, dz) -> new SandHaze(options, level, x, y, z, dx, dy, dz, sprites)));
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, event -> {
            if (event.getLevel().isClientSide && event.getEntity() instanceof WormEntity worm) {
                Minecraft.getInstance().getSoundManager().play(new WormRumble(worm));
            }
        });
    }

    /** A normal day and night cycle with no clouds. */
    private static final class ArrakisSky extends DimensionSpecialEffects {
        private ArrakisSky() {
            super(Float.NaN, true, SkyType.NORMAL, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return color.multiply(brightness * 0.94 + 0.06, brightness * 0.94 + 0.06, brightness * 0.91 + 0.09);
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }
    }
}
