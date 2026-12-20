package com.ecrea.elementmagic.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * レールガン専用のシアン白発光電撃スパークパーティクル。
 */
public class RailgunSparkParticle extends TextureSheetParticle {

    private final float startSize;
    private final float rotSpeed;

    protected RailgunSparkParticle(ClientLevel level, double x, double y, double z,
                                   double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.friction = 0.88f;
        this.gravity = 0.0f;
        this.lifetime = 8 + this.random.nextInt(8);
        this.startSize = 0.22f + this.random.nextFloat() * 0.18f;
        this.quadSize = this.startSize;
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.oRoll = this.roll;
        this.rotSpeed = (this.random.nextFloat() - 0.5f) * 0.5f;
        this.rCol = 0.72f + this.random.nextFloat() * 0.28f;
        this.gCol = 0.94f + this.random.nextFloat() * 0.06f;
        this.bCol = 1.0f;
        this.alpha = 1.0f;
        this.hasPhysics = false;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll += this.rotSpeed;
        float progress = (float) this.age / (float) Math.max(1, this.lifetime);
        this.quadSize = this.startSize * (1.0f - progress * 0.75f);
        this.alpha = Math.max(0.0f, 1.0f - progress * progress);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xd, double yd, double zd) {
            return new RailgunSparkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
