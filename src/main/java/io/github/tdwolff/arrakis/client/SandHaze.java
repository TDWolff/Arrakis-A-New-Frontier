package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.worm.SandHazeOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** A puff of golden dust that billows out, spreads and thins away. */
final class SandHaze extends TextureSheetParticle {
    private static final float OPACITY = 0.5F;

    private final float size;

    SandHaze(SandHazeOptions options, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        // Quads are measured from the middle.
        size = options.size() / 2;
        quadSize = size * 0.8F;
        lifetime = Math.max(1, options.ticks());
        hasPhysics = false;
        friction = 0.93F;
        xd = dx;
        yd = dy;
        zd = dz;
        float shade = 0.86F + random.nextFloat() * 0.14F;
        setColor(0.89F * shade, 0.73F * shade, 0.49F * shade);
        alpha = 0;
    }

    @Override
    public void tick() {
        super.tick();
        float life = (float) age / lifetime;
        alpha = Math.max(0, OPACITY * Math.min(1, life * 8) * (1 - life));
        quadSize = size * (0.8F + 0.95F * life);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
