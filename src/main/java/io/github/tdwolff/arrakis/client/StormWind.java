package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** The sound of a storm: a roar that can be heard coming, or the hiss of sand flying past. Walls and roofs dull both. */
final class StormWind extends AbstractTickableSoundInstance {
    private final boolean sand;

    StormWind(boolean sand) {
        super(sand ? ArrakisEntities.STORM_SAND.get() : ArrakisEntities.STORM_ROAR.get(), SoundSource.WEATHER, RandomSource.create());
        this.sand = sand;
        looping = true;
        delay = 0;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0;
    }

    @Override
    public void tick() {
        if (StormView.storm == null) {
            volume -= 0.02F;
            if (volume <= 0) {
                stop();
            }
            return;
        }
        float air = StormView.air(1);
        float near = StormView.near();
        boolean indoors = StormView.sheltered && StormView.roofed;
        float wanted = sand ? air * (indoors ? 0.12F : StormView.sheltered ? 0.35F : 0.9F)
                : near * near * (indoors ? 0.4F : StormView.sheltered ? 0.7F : 1);
        volume += (wanted - volume) * 0.08F;
        pitch = Mth.lerp(0.05F, pitch, indoors ? 0.8F : 1);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
