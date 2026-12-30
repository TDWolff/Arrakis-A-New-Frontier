package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The rumble that follows a travelling worm. Older worms are deeper and carry further. */
final class WormRumble extends AbstractTickableSoundInstance {
    private final WormEntity worm;

    WormRumble(WormEntity worm) {
        super(ArrakisEntities.WORM_RUMBLE.get(), SoundSource.HOSTILE, RandomSource.create());
        this.worm = worm;
        looping = true;
        delay = 0;
        update();
    }

    @Override
    public void tick() {
        if (worm.isRemoved()) {
            stop();
        } else {
            update();
        }
    }

    private void update() {
        WormAge age = worm.age();
        x = worm.getX();
        y = worm.getY();
        z = worm.getZ();
        pitch = switch (age) {
            case JUVENILE -> 1.25F;
            case ADULT -> 1;
            case GRANDFATHER -> 0.6F;
        };
        float fade = worm.isDiving() ? Math.max(0, 1 - (float) (worm.diveTravel(0) / WormEntity.BODY_LENGTH)) : 1;
        volume = fade * worm.strength(1) * (age == WormAge.GRANDFATHER ? 2 : age == WormAge.ADULT ? 1 : 0.7F);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
