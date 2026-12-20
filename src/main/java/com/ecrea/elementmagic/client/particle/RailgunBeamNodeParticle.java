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
 * レールガンのビーム軌跡に沿って残留するプラズマ発光ノードパーティクル。
 */
public class RailgunBeamNodeParticle extends TextureSheetParticle {

    private final float startSize;

    protected RailgunBeamNodeParticle(ClientLevel level, double x, double y, double z,
                                      double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd);
        this.xd = xd * 0.15;
        this.yd = yd * 0.15;
        this.zd = zd * 0.15;
        this.friction = 0.92f;
        this.gravity = 0.0f;
        this.lifetime = 14 + this.random.nextInt(5);
        this.startSize = 0.36f + this.random.nextFloat() * 0.14f;
        this.quadSize = this.startSize;
        this.rCol = 0.78f;
        this.gCol = 0.97f;
        this.bCol = 1.0f;
        this.alpha = 0.92f;
        this.hasPhysics = false;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float progress = (float) this.age / (float) Math.max(1, this.lifetime);
        this.quadSize = this.startSize * (1.0f - progress * 0.85f);
        this.alpha = Math.max(0.0f, (1.0f - progress) * 0.92f);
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
            return new RailgunBeamNodeParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
