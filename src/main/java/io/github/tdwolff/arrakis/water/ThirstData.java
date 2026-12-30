package io.github.tdwolff.arrakis.water;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** One player's water, counted in half drops like hunger, and how hot they are. */
public final class ThirstData {
    public static final int FULL = 20;
    /** Players are told about their heat in steps this fine. */
    private static final int HEAT_STEPS = 100;

    public static final Codec<ThirstData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, FULL).fieldOf("water").forGetter(ThirstData::water),
            Codec.DOUBLE.optionalFieldOf("used", 0.0).forGetter(data -> data.used),
            Codec.FLOAT.optionalFieldOf("heat", 0F).forGetter(ThirstData::heat),
            Codec.DOUBLE.optionalFieldOf("caught", 0.0).forGetter(data -> data.caught)
    ).apply(instance, ThirstData::new));
    public static final StreamCodec<ByteBuf, ThirstData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ThirstData::water, ByteBufCodecs.BOOL, ThirstData::active, ByteBufCodecs.FLOAT, ThirstData::heat,
            (water, active, heat) -> {
                var data = new ThirstData(water, 0, heat, 0);
                data.active = active;
                return data;
            });

    private int water;
    /** How much of the next half drop is already gone. */
    private double used;
    private float heat;
    /** How much of the next half drop a stillsuit has caught. */
    private double caught;
    /** Whether this player gets thirsty where they are. The bar only shows if so. */
    boolean active;
    int dryTicks;
    /** How strongly the sun shone on this player when last checked. */
    double sunlight;

    public ThirstData() {
        this(FULL, 0, 0, 0);
    }

    private ThirstData(int water, double used, float heat, double caught) {
        this.water = water;
        this.used = used;
        this.heat = Mth.clamp(heat, 0, 1);
        this.caught = caught;
    }

    public int water() {
        return water;
    }

    /** From 0 for cool to 1 for as hot as it gets. */
    public float heat() {
        return heat;
    }

    /** Returns whether the glow on screen should change. */
    public boolean setHeat(double amount) {
        int before = Math.round(heat * HEAT_STEPS);
        heat = (float) Mth.clamp(amount, 0, 1);
        return Math.round(heat * HEAT_STEPS) != before;
    }

    public boolean active() {
        return active;
    }

    public boolean isDry() {
        return active && water == 0;
    }

    public void setWater(int amount) {
        water = Mth.clamp(amount, 0, FULL);
        used = 0;
    }

    /** Adds water without forgetting how much of a half drop is already gone, or many small sips would give free water. */
    void add(int amount) {
        water = Mth.clamp(water + amount, 0, FULL);
    }

    /** Catches some lost water. Returns how many whole half drops that makes. */
    int catchWater(double amount) {
        caught += amount;
        int whole = (int) caught;
        caught -= whole;
        return whole;
    }

    /** Uses up water. Returns whether the bar changed. */
    boolean use(double amount) {
        int before = water;
        used += amount;
        while (used >= 1 && water > 0) {
            used--;
            water--;
        }
        if (water == 0) {
            used = 0;
        }
        return water != before;
    }
}
