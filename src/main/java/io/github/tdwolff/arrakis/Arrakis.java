package io.github.tdwolff.arrakis;

import com.mojang.logging.LogUtils;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.ChooseCharacterPayload;
import io.github.tdwolff.arrakis.character.MentalMapSink;
import io.github.tdwolff.arrakis.character.RecallPayload;
import io.github.tdwolff.arrakis.character.RecalledPayload;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import io.github.tdwolff.arrakis.registry.SpiceBlocks;
import io.github.tdwolff.arrakis.registry.WreckBlocks;
import io.github.tdwolff.arrakis.spice.BlowHarm;
import io.github.tdwolff.arrakis.spice.SpiceBlows;
import io.github.tdwolff.arrakis.spice.SpiceFields;
import io.github.tdwolff.arrakis.spice.SpicePayload;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.storm.StormHarm;
import io.github.tdwolff.arrakis.storm.StormPayload;
import io.github.tdwolff.arrakis.tent.SleepPayload;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.water.SipPayload;
import io.github.tdwolff.arrakis.water.SleptNights;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.world.ArrakisSpawn;
import io.github.tdwolff.arrakis.world.DuneProfile;
import io.github.tdwolff.arrakis.world.InFormation;
import io.github.tdwolff.arrakis.world.OriginDistance;
import io.github.tdwolff.arrakis.world.OwnWildlife;
import io.github.tdwolff.arrakis.world.RockFormations;
import io.github.tdwolff.arrakis.worm.PassingWorms;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.SmashedDunes;
import io.github.tdwolff.arrakis.worm.WormCommands;
import io.github.tdwolff.arrakis.worm.WormHearing;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(Arrakis.MOD_ID)
public final class Arrakis {
    public static final String MOD_ID = "arrakis";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Arrakis(IEventBus modBus, ModContainer container) {
        // These add to the same registers, so they have to come first.
        WreckBlocks.register(modBus);
        ArrakisGear.register(modBus);
        FarmBlocks.register(modBus);
        SpiceBlocks.register(modBus);
        ArrakisBlocks.register(modBus);
        ArrakisAttachments.register(modBus);
        ArrakisEntities.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, ArrakisConfig.SPEC);
        modBus.addListener(RegisterEvent.class, event -> event.register(Registries.DENSITY_FUNCTION_TYPE, types -> {
            types.register(id("dune_profile"), DuneProfile.CODEC.codec());
            types.register(id("origin_distance"), OriginDistance.CODEC.codec());
            types.register(id("rock_formations"), RockFormations.CODEC.codec());
        }));
        modBus.addListener(RegisterEvent.class, event -> event.register(
                Registries.MATERIAL_CONDITION, id("in_formation"), InFormation.CODEC::codec));
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1")
                .playToServer(SipPayload.TYPE, SipPayload.CODEC, SipPayload::handle)
                .playToServer(SleepPayload.TYPE, SleepPayload.CODEC, SleepPayload::handle)
                .playToServer(ChooseCharacterPayload.TYPE, ChooseCharacterPayload.CODEC, ChooseCharacterPayload::handle)
                .playToServer(RecallPayload.TYPE, RecallPayload.CODEC, RecallPayload::handle)
                .playToClient(RecalledPayload.TYPE, RecalledPayload.CODEC, (payload, context) -> MentalMapSink.accept(payload.places()))
                .playToClient(StormPayload.TYPE, StormPayload.CODEC, StormPayload::handle)
                .playToClient(SpicePayload.TYPE, SpicePayload.CODEC, SpicePayload::handle));
        NeoForge.EVENT_BUS.addListener(Characters::onLogin);
        NeoForge.EVENT_BUS.addListener(Characters::onRespawn);
        NeoForge.EVENT_BUS.addListener(Characters::onChangeDimension);
        NeoForge.EVENT_BUS.addListener(Characters::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Characters::onDamage);
        NeoForge.EVENT_BUS.addListener(ArrakisSpawn::onCreateSpawn);
        NeoForge.EVENT_BUS.addListener(OwnWildlife::onPhantoms);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() -> {
            Thirst.registerRule();
            Sandstorms.registerRule();
            SpiceBlows.registerRule();
        }));
        NeoForge.EVENT_BUS.addListener(Sandstorms::onLogin);
        NeoForge.EVENT_BUS.addListener(Sandstorms::onRespawn);
        NeoForge.EVENT_BUS.addListener(Sandstorms::onChangeDimension);
        NeoForge.EVENT_BUS.addListener(Sandstorms::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SpiceBlows::onLogin);
        NeoForge.EVENT_BUS.addListener(SpiceBlows::onRespawn);
        NeoForge.EVENT_BUS.addListener(SpiceBlows::onChangeDimension);
        NeoForge.EVENT_BUS.addListener(SpiceBlows::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SpiceFields::onLevelTick);
        NeoForge.EVENT_BUS.addListener(BlowHarm::onDrops);
        NeoForge.EVENT_BUS.addListener(StormHarm::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PassingWorms::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WormHearing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(WormHearing::onBreakBlock);
        NeoForge.EVENT_BUS.addListener(Stilltent::onContinueSleeping);
        NeoForge.EVENT_BUS.addListener(Thirst::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Thirst::onHeal);
        NeoForge.EVENT_BUS.addListener(SleptNights::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(SmashedDunes::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SinkholeEntity::onDrops);
        NeoForge.EVENT_BUS.addListener(SinkholeEntity::onExperienceDrop);
        NeoForge.EVENT_BUS.addListener(WormCommands::onRegister);
        LOGGER.info("{} {} loaded", container.getModInfo().getDisplayName(), container.getModInfo().getVersion());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
