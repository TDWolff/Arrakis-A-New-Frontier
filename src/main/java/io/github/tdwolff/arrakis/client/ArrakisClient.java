package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.MentalMapSink;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.tent.SleepPayload;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.water.WaterJugItem;
import io.github.tdwolff.arrakis.water.SipPayload;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

@Mod(value = Arrakis.MOD_ID, dist = Dist.CLIENT)
public final class ArrakisClient {
    private static final KeyMapping SIP = new KeyMapping("key.arrakis.sip", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            InputConstants.KEY_G, "key.categories.arrakis");

    private static final KeyMapping FOCUS = new KeyMapping("key.arrakis.focus", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            InputConstants.KEY_V, "key.categories.arrakis");

    public ArrakisClient(IEventBus modBus) {
        StillsuitModels.register(modBus);
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.register(SIP);
            event.register(FOCUS);
        });
        MentalMapSink.set(MentalMap::recall);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            CharacterClient.tick(Minecraft.getInstance(), FOCUS);
            Seismograph.tick(Minecraft.getInstance());
            StormView.tick(Minecraft.getInstance());
            SpiceView.tick(Minecraft.getInstance());
            DrumSandSound.tick(Minecraft.getInstance());
            // Jumps from before someone got in must not count, so they are always cleared away.
            while (Minecraft.getInstance().options.keyJump.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof Stilltent) {
                    PacketDistributor.sendToServer(new SleepPayload());
                }
            }
            while (SIP.consumeClick()) {
                if (Minecraft.getInstance().player != null) {
                    PacketDistributor.sendToServer(new SipPayload());
                }
            }
        });
        modBus.addListener(RegisterDimensionSpecialEffectsEvent.class,
                event -> event.register(Arrakis.id("arrakis"), new ArrakisSky()));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerEntityRenderer(ArrakisEntities.WORM.get(), WormRenderer::new);
            event.registerEntityRenderer(ArrakisEntities.SINKHOLE.get(), SinkholeRenderer::new);
            event.registerEntityRenderer(ArrakisEntities.DESERT_MOUSE.get(), DesertMouseRenderer::new);
            event.registerEntityRenderer(ArrakisEntities.STILLTENT.get(), StilltentRenderer::new);
            event.registerBlockEntityRenderer(ArrakisBlocks.THUMPER_ENTITY.get(), ThumperRenderer::new);
            event.registerBlockEntityRenderer(ArrakisGear.GLOWGLOBE_ENTITY.get(), GlowglobeRenderer::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
                event -> event.registerLayerDefinition(DesertMouseModel.LAYER, DesertMouseModel::create));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
            for (var model : event.getSkins()) {
                if (event.getSkin(model) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new SpiceEyes(renderer));
                }
            }
        });
        modBus.addListener(ModelEvent.RegisterAdditional.class, event -> {
            event.register(ThumperRenderer.TOP);
            event.register(GlowglobeRenderer.LAMP);
            event.register(GlowglobeRenderer.GLOW);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, event -> {
            event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, Arrakis.id("thirst"), ThirstBar::render);
            // Above every bar, whatever else is showing.
            event.registerAbove(VanillaGuiLayers.AIR_LEVEL, Arrakis.id("seismograph"), Seismograph::render);
            // Under the hotbar and the bars, so they stay readable.
            event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Arrakis.id("heat"), HeatGlow::render);
            event.registerBelow(Arrakis.id("heat"), Arrakis.id("storm"), StormView::tint);
            event.registerAbove(Arrakis.id("heat"), Arrakis.id("drum_sand"), DrumSandEdge::render);
            event.registerAbove(Arrakis.id("heat"), Arrakis.id("mental_map"), MentalMap::render);
        });
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> ItemProperties.register(
                ArrakisBlocks.WATER_JUG.get(), Arrakis.id("drinks"),
                (stack, level, entity, seed) -> (float) WaterJugItem.drinks(stack) / WaterJugItem.CAPACITY)));
        modBus.addListener(RegisterParticleProvidersEvent.class,
                event -> event.registerSpriteSet(ArrakisEntities.SAND_HAZE.get(), sprites ->
                        (options, level, x, y, z, dx, dy, dz) -> new SandHaze(options, level, x, y, z, dx, dy, dz, sprites)));
        NeoForge.EVENT_BUS.addListener(StormView::fogDistance);
        NeoForge.EVENT_BUS.addListener(StormView::fogColour);
        NeoForge.EVENT_BUS.addListener(StormDust::render);
        NeoForge.EVENT_BUS.addListener(SpiceView::shake);
        NeoForge.EVENT_BUS.addListener(SpicePlume::render);
        NeoForge.EVENT_BUS.addListener(SpiceWave::render);
        NeoForge.EVENT_BUS.addListener(StilltentRenderer::hideOccupant);
        NeoForge.EVENT_BUS.addListener(ThatchBedSleeper::before);
        NeoForge.EVENT_BUS.addListener(ThatchBedSleeper::after);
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

        /** Inside a storm there is nothing but dust to see up there. */
        @Override
        public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera, Matrix4f projection,
                                 boolean isFoggy, Runnable setupFog) {
            return StormView.hidesSky();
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
