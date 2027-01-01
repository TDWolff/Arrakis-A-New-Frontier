package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The gas groaning under the sand. It follows the shaking of the screen, and rises in pitch towards the end. */
final class SpiceRumble extends AbstractTickableSoundInstance {
    SpiceRumble() {
        super(ArrakisEntities.SPICE_RUMBLE.get(), SoundSource.AMBIENT, RandomSource.create());
        looping = true;
        delay = 0;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0;
    }

    @Override
    public void tick() {
        if (SpiceView.blow == null) {
            stop();
            return;
        }
        volume = (float) Math.min(1, SpiceView.rumble() * 1.3);
        // A big one is deeper.
        pitch = 1.35F - 0.5F * (float) SpiceView.blow.size().power + 0.2F * (float) SpiceView.rumble();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
