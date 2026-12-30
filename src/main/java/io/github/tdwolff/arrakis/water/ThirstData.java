package io.github.tdwolff.arrakis.water;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** One player's water, counted in half drops like hunger. */
public final class ThirstData {
    public static final int FULL = 20;

    public static final Codec<ThirstData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, FULL).fieldOf("water").forGetter(ThirstData::water),
            Codec.DOUBLE.optionalFieldOf("used", 0.0).forGetter(data -> data.used)
    ).apply(instance, ThirstData::new));
    public static final StreamCodec<ByteBuf, ThirstData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ThirstData::water, ByteBufCodecs.BOOL, ThirstData::active,
            (water, active) -> {
                var data = new ThirstData(water, 0);
                data.active = active;
                return data;
            });

    private int water;
    /** How much of the next half drop is already gone. */
    private double used;
    /** Whether this player gets thirsty where they are. The bar only shows if so. */
    boolean active;
    int dryTicks;

    public ThirstData() {
        this(FULL, 0);
    }

    private ThirstData(int water, double used) {
        this.water = water;
        this.used = used;
    }

    public int water() {
        return water;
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
