package io.github.tdwolff.arrakis.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Low golden dust that hangs behind a worm, spreading as it thins out. */
final class SandHaze extends TextureSheetParticle {
    private static final float OPACITY = 0.18F;

    SandHaze(ClientLevel level, double x, double y, double z, double size, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        quadSize = (float) size * (0.7F + random.nextFloat() * 0.6F);
        lifetime = 60 + random.nextInt(60);
        hasPhysics = false;
        xd = random.nextGaussian() * 0.01;
        yd = 0.01;
        zd = random.nextGaussian() * 0.01;
        float shade = 0.85F + random.nextFloat() * 0.15F;
        setColor(0.90F * shade, 0.72F * shade, 0.46F * shade);
        alpha = 0;
    }

    @Override
    public void tick() {
        super.tick();
        float life = (float) age / lifetime;
        alpha = OPACITY * Math.min(1, life * 8) * (1 - life);
        quadSize *= 1.004F;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
