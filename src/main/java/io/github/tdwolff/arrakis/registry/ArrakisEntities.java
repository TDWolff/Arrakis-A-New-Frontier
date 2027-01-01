package io.github.tdwolff.arrakis.registry;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.nature.DesertMouse;
import io.github.tdwolff.arrakis.spice.SpiceSize;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.worm.SandHazeOptions;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ArrakisEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Arrakis.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Arrakis.MOD_ID);

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, Arrakis.MOD_ID);

    /** Not saved: a worm that unloads has gone back into the deep. */
    public static final DeferredHolder<EntityType<?>, EntityType<WormEntity>> WORM = ENTITIES.register("worm",
            () -> EntityType.Builder.<WormEntity>of(WormEntity::new, MobCategory.MISC)
                    .sized(1, 1).fireImmune().noSave().clientTrackingRange(16).updateInterval(1).build("worm"));

    /** Saved, because it holds the blocks it has to put back. */
    public static final DeferredHolder<EntityType<?>, EntityType<SinkholeEntity>> SINKHOLE = ENTITIES.register("sinkhole",
            () -> EntityType.Builder.<SinkholeEntity>of(SinkholeEntity::new, MobCategory.MISC)
                    .sized(1, 1).fireImmune().noSummon().clientTrackingRange(16).updateInterval(20).build("sinkhole"));

    public static final DeferredHolder<EntityType<?>, EntityType<Stilltent>> STILLTENT = ENTITIES.register("stilltent",
            () -> EntityType.Builder.<Stilltent>of(Stilltent::new, MobCategory.MISC)
                    .sized(2.2F, 1.3F).clientTrackingRange(10).updateInterval(20).build("stilltent"));

    /** Ambient, so they come and go around players instead of being used up. */
    public static final DeferredHolder<EntityType<?>, EntityType<DesertMouse>> DESERT_MOUSE = ENTITIES.register("desert_mouse",
            () -> EntityType.Builder.of(DesertMouse::new, MobCategory.AMBIENT)
                    .sized(0.45F, 0.55F).eyeHeight(0.4F).clientTrackingRange(8).build("desert_mouse"));

    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_SINKHOLE = SOUNDS.register("worm.sinkhole",
            id -> SoundEvent.createVariableRangeEvent(id));
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_RUMBLE = SOUNDS.register("worm.rumble",
            id -> SoundEvent.createVariableRangeEvent(id));

    /** Two knocks from deep in the throat. Thumpers copy the beat of it. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_CALL = SOUNDS.register("worm.call",
            id -> SoundEvent.createVariableRangeEvent(id));

    /** Bursting high out of the sand, and crashing back into it. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_BREACH = SOUNDS.register("worm.breach",
            id -> SoundEvent.createVariableRangeEvent(id));
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_SLAM = SOUNDS.register("worm.slam",
            id -> SoundEvent.createVariableRangeEvent(id));

    public static final DeferredHolder<SoundEvent, SoundEvent> THUMPER_THUMP = SOUNDS.register("thumper.thump",
            id -> SoundEvent.createVariableRangeEvent(id));

    /** Heard from far off, and the hiss of the sand once it is all around. */
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_ROAR = SOUNDS.register("storm.roar",
            id -> SoundEvent.createVariableRangeEvent(id));
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_SAND = SOUNDS.register("storm.sand",
            id -> SoundEvent.createVariableRangeEvent(id));

    public static final DeferredHolder<SoundEvent, SoundEvent> DRUM_SAND = SOUNDS.register("drum_sand.drumming",
            id -> SoundEvent.createVariableRangeEvent(id));

    public static final DeferredHolder<SoundEvent, SoundEvent> SPICE_RUMBLE = SOUNDS.register("spice.rumble",
            id -> SoundEvent.createVariableRangeEvent(id));
    private static final DeferredHolder<SoundEvent, SoundEvent> SMALL_BLOW = SOUNDS.register("spice.blow.small",
            id -> SoundEvent.createVariableRangeEvent(id));
    private static final DeferredHolder<SoundEvent, SoundEvent> MEDIUM_BLOW = SOUNDS.register("spice.blow.medium",
            id -> SoundEvent.createVariableRangeEvent(id));
    private static final DeferredHolder<SoundEvent, SoundEvent> LARGE_BLOW = SOUNDS.register("spice.blow.large",
            id -> SoundEvent.createVariableRangeEvent(id));

    public static final DeferredHolder<ParticleType<?>, SandHazeOptions.Type> SAND_HAZE =
            PARTICLES.register("sand_haze", SandHazeOptions.Type::new);

    private ArrakisEntities() {}

    public static SoundEvent blowSound(SpiceSize size) {
        return switch (size) {
            case SMALL -> SMALL_BLOW.get();
            case MEDIUM -> MEDIUM_BLOW.get();
            case LARGE -> LARGE_BLOW.get();
        };
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(EntityAttributeCreationEvent.class, event -> event.put(DESERT_MOUSE.get(), DesertMouse.createAttributes().build()));
        modBus.addListener(RegisterSpawnPlacementsEvent.class, event -> event.register(DESERT_MOUSE.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, DesertMouse::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
    }
}
