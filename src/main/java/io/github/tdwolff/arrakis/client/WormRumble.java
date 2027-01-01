package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The sand rushing around a travelling worm, and the calls it makes on the way. Older worms are deeper and carry further. */
final class WormRumble extends AbstractTickableSoundInstance {
    /** Ticks between one call and the next. */
    private static final int LEAST_QUIET = 70;
    private static final int MOST_QUIET = 160;

    private final WormEntity worm;
    private int quiet = 30;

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
            call();
        }
    }

    /** It falls silent once it attacks or goes under. */
    private void call() {
        if (worm.isDiving() || worm.isGaping() || --quiet > 0) {
            return;
        }
        quiet = random.nextIntBetweenInclusive(LEAST_QUIET, MOST_QUIET);
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ArrakisEntities.WORM_CALL.get(), SoundSource.HOSTILE,
                volume, pitch * (0.94F + random.nextFloat() * 0.12F), RandomSource.create(), x, y, z));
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
