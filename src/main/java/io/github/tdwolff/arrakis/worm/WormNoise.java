package io.github.tdwolff.arrakis.worm;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How much noise one player has built up on the sand. */
public final class WormNoise {
    public static final float MAX = 100;
    /** A worm that has heard a player keeps after them until their noise fades to this. */
    private static final float LOST = 30;
    /** At each of these a worm may hear a player early. */
    public static final int FIRST_CHANCE = 50;
    public static final int SECOND_CHANCE = 75;

    public static final Codec<WormNoise> CODEC = Codec.FLOAT.xmap(WormNoise::new, WormNoise::level);

    /** What a player sees of their own noise. */
    public static final StreamCodec<ByteBuf, WormNoise> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, WormNoise::level, ByteBufCodecs.DOUBLE, WormNoise::loudness, ByteBufCodecs.BOOL, WormNoise::heard,
            (level, loudness, heard) -> {
                var noise = new WormNoise(level);
                noise.loudness = loudness;
                noise.heard = heard;
                return noise;
            });

    private float level;
    private boolean heard;
    private double loudness;
    /** The last of the chances that came up. They only come up again once a player has been quiet. */
    private int passed;
    /** The passing worm that has noticed this player, and where it last was. If one comes for them, it is that one. */
    private WormAge drawn;
    private Vec3 drawnFrom;
    private int sent;
    boolean onSand;
    boolean showReadout;
    Vec3 lastPosition;
    /** The last place the player was loud enough to hear. */
    Vec3 heardAt;

    public WormNoise() {}

    private WormNoise(float level) {
        this.level = Mth.clamp(level, 0, MAX);
        // Joining the world again is no reason for another chance.
        passed = reached();
    }

    public float level() {
        return level;
    }

    /** Whether a worm has heard this player and not yet lost them. */
    public boolean heard() {
        return heard;
    }

    /** Noise being made right now, per second. Fades over about half a second, so a missed step changes nothing. */
    public double loudness() {
        return loudness;
    }

    private int reached() {
        return level >= SECOND_CHANCE ? SECOND_CHANCE : level >= FIRST_CHANCE ? FIRST_CHANCE : 0;
    }

    /** Which chance to be heard has just come up, or 0 if none has. Each comes up once. */
    public int newChance() {
        if (heard || reached() <= passed) {
            return 0;
        }
        passed = reached();
        return passed;
    }

    void draw(WormEntity worm) {
        drawn = worm.age();
        drawnFrom = worm.position();
    }

    public boolean isDrawn() {
        return drawn != null;
    }

    /** The age of the worm that has noticed this player in passing, or null. */
    public WormAge drawn() {
        return drawn;
    }

    Vec3 drawnFrom() {
        return drawnFrom;
    }

    /** Sets a worm on a player before they reach the limit. */
    void hear() {
        heard = true;
    }

    void silence() {
        level = 0;
        passed = 0;
        drawn = null;
        heard = false;
    }

    /** Whether what the player sees has changed enough since the last time this was asked to be worth sending. */
    boolean hasNews() {
        int now = Math.round(level) * 1000 + (int) Math.round(loudness * 2) * 2 + (heard ? 1 : 0);
        boolean news = now != sent;
        sent = now;
        return news;
    }

    void make(double perSecond) {
        loudness = Mth.lerp(0.1, loudness, perSecond);
    }

    void change(double amount) {
        level = Mth.clamp((float) (level + amount), 0, MAX);
        if (level >= MAX) {
            heard = true;
        } else if (level <= LOST) {
            heard = false;
            passed = 0;
            drawn = null;
        }
    }
}
