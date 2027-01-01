package io.github.tdwolff.arrakis;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Difficulty settings, decided by the server. */
public final class ArrakisConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue SPRINT_NOISE;
    public static final ModConfigSpec.DoubleValue WALK_NOISE;
    public static final ModConfigSpec.DoubleValue SNEAK_NOISE;
    public static final ModConfigSpec.DoubleValue DRUM_NOISE;
    public static final ModConfigSpec.DoubleValue DRUM_SNEAK_NOISE;
    public static final ModConfigSpec.DoubleValue SPICE_NOISE;
    public static final ModConfigSpec.DoubleValue SPICE_DIG_NOISE;
    public static final ModConfigSpec.DoubleValue FADE_ON_SAND;
    public static final ModConfigSpec.DoubleValue FADE_OFF_SAND;

    public static final ModConfigSpec.DoubleValue CHANCE_AT_50;
    public static final ModConfigSpec.DoubleValue CHANCE_AT_75;

    public static final ModConfigSpec.DoubleValue THUMPER_NOISE;

    public static final ModConfigSpec.IntValue DEEP_DESERT_DISTANCE;
    public static final ModConfigSpec.DoubleValue FROM_BELOW_CHANCE;
    public static final ModConfigSpec.DoubleValue PASSING_DAYS;

    public static final ModConfigSpec.DoubleValue STORM_DAYS;
    public static final ModConfigSpec.DoubleValue STORM_CHANCE;

    public static final ModConfigSpec.DoubleValue SPICE_BLOW_MINUTES;
    public static final ModConfigSpec.IntValue SPICE_BLOW_CHUNKS;

    public static final ModConfigSpec.IntValue WATER_TICKS;
    public static final ModConfigSpec.IntValue HEAT_TICKS;
    public static final ModConfigSpec.IntValue COOL_TICKS;
    public static final ModConfigSpec.DoubleValue HEAT_DRAIN;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.comment("How well sandworms hear players. A worm always comes when a player's noise reaches 100.").push("worm_hearing");
        SPRINT_NOISE = builder.comment("Noise per block sprinted or ridden on sand").defineInRange("sprintNoise", 1.6, 0, 100);
        WALK_NOISE = builder.comment("Noise per block walked on sand").defineInRange("walkNoise", 0.8, 0, 100);
        SNEAK_NOISE = builder.comment("Noise per block sneaked on sand").defineInRange("sneakNoise", 0.05, 0, 100);
        DRUM_NOISE = builder.comment("How many times louder steps are on drum sand").defineInRange("drumSandNoise", 2.0, 1, 100);
        DRUM_SNEAK_NOISE = builder.comment("How many times louder sneaking is on drum sand").defineInRange("drumSandSneakNoise", 1.7, 1, 100);
        SPICE_NOISE = builder.comment("How many times louder steps are on spice").defineInRange("spiceNoise", 2.0, 1, 100);
        SPICE_DIG_NOISE = builder.comment("Noise per block of spice dug up").defineInRange("spiceDigNoise", 5.5, 0, 100);
        FADE_ON_SAND = builder.comment("Noise lost per second on sand").defineInRange("fadeOnSand", 1.5, 0, 100);
        FADE_OFF_SAND = builder.comment("Noise lost per second on rock").defineInRange("fadeOffSand", 8.0, 0, 100);
        CHANCE_AT_50 = builder.comment("How likely a worm already comes at 50 noise, from 0 to 1").defineInRange("chanceAt50", 0.1, 0, 1);
        CHANCE_AT_75 = builder.comment("How likely a worm already comes at 75 noise, from 0 to 1").defineInRange("chanceAt75", 0.5, 0, 1);
        THUMPER_NOISE = builder.comment("Noise per second from a thumper. Walking makes about 3.5 and sprinting 9. Worms go for the louder one.")
                .defineInRange("thumperNoise", 6.0, 0, 100);
        builder.pop();
        builder.push("worms");
        DEEP_DESERT_DISTANCE = builder.comment("Blocks from the world spawn until adult worms are as common as they get")
                .defineInRange("deepDesertDistance", 2000, 0, 30_000_000);
        FROM_BELOW_CHANCE = builder.comment("How often a worm opens a sinkhole beneath its prey instead of charging it, from 0 to 1")
                .defineInRange("fromBelowChance", 0.15, 0, 1);
        PASSING_DAYS = builder.comment("Days between one harmless worm passing by and the next, give or take half as many")
                .defineInRange("daysBetweenPassingWorms", 1.0, 0.01, 10_000);
        builder.pop();
        builder.push("sandstorms");
        STORM_DAYS = builder.comment("Days between one chance of a sandstorm and the next, give or take half a day")
                .defineInRange("daysBetweenChances", 3.0, 0.1, 10_000);
        STORM_CHANCE = builder.comment("How likely a storm is each time, from 0 to 1").defineInRange("stormChance", 0.5, 0, 1);
        builder.pop();
        builder.push("spice");
        SPICE_BLOW_MINUTES = builder.comment("Most minutes between one spice blow and the next. It can be up to 2 minutes less. A blow takes 5 minutes to build up.")
                .defineInRange("minutesBetweenBlows", 10.0, 1, 10_000);
        SPICE_BLOW_CHUNKS = builder.comment("How many chunks from a player spice can blow").defineInRange("blowDistance", 36, 1, 256);
        builder.pop();
        builder.push("water");
        WATER_TICKS = builder.comment("Ticks a full bar of water lasts when taking it easy in the open. Sprinting and heat use it faster.")
                .defineInRange("fullBarTicks", 24000, 200, 10_000_000);
        // Renamed from heatUpTicks, so that worlds with the old, slower value in their config get this one.
        HEAT_TICKS = builder.comment("Ticks under a high sun on sand until a player is as hot as they can get, even standing still. Rock takes twice as long.")
                .defineInRange("sunHeatTicks", 2000, 20, 10_000_000);
        COOL_TICKS = builder.comment("Ticks out of the sun to cool down from there").defineInRange("coolDownTicks", 1800, 20, 10_000_000);
        HEAT_DRAIN = builder.comment("How many times faster water is used at full heat. It grows exponentially up to this.")
                .defineInRange("heatDrain", 8.0, 1, 100);
        builder.pop();
        SPEC = builder.build();
    }

    private ArrakisConfig() {}
}
