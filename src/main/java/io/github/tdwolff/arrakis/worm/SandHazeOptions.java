package io.github.tdwolff.arrakis.worm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One puff in a cloud of dust.
 *
 * @param size  blocks across
 * @param ticks how long it hangs in the air
 */
public record SandHazeOptions(float size, int ticks) implements ParticleOptions {
    /** Always shown, so wormsign can be seen from far away even on low particle settings. */
    public static final class Type extends ParticleType<SandHazeOptions> {
        private static final MapCodec<SandHazeOptions> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.fieldOf("size").forGetter(SandHazeOptions::size),
                Codec.INT.fieldOf("ticks").forGetter(SandHazeOptions::ticks)
        ).apply(instance, SandHazeOptions::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, SandHazeOptions> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, SandHazeOptions::size, ByteBufCodecs.VAR_INT, SandHazeOptions::ticks, SandHazeOptions::new);

        public Type() {
            super(true);
        }

        @Override
        public MapCodec<SandHazeOptions> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, SandHazeOptions> streamCodec() {
            return STREAM_CODEC;
        }
    }

    @Override
    public ParticleType<?> getType() {
        return ArrakisEntities.SAND_HAZE.get();
    }
}
