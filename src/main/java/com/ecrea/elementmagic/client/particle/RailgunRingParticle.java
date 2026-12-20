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
 * レールガン専用の膨張する電磁衝撃波リングパーティクル。
 * 速度ベクトル(xd, yd, zd)の大きさに応じてリングの最大サイズをスケーリングする。
 */
public class RailgunRingParticle extends TextureSheetParticle {

    private final float baseScale;
    private final float maxScale;

    protected RailgunRingParticle(ClientLevel level, double x, double y, double z,
                                  double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, 0.0, 0.0, 0.0);
        // xdをスケール係数として利用（0以下なら標準サイズ）
        float scaleHint = (float) Math.max(0.6D, Math.abs(xd));
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.gravity = 0.0f;
        this.lifetime = 12;
        this.baseScale = 0.35f * scaleHint;
        this.maxScale = 1.65f * scaleHint;
        this.quadSize = this.baseScale;
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.oRoll = this.roll;
        this.rCol = 0.55f;
        this.gCol = 0.95f;
        this.bCol = 1.0f;
        this.alpha = 0.95f;
        this.hasPhysics = false;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll += 0.06f;
        float progress = (float) this.age / (float) Math.max(1, this.lifetime);
        float easeOut = 1.0f - (1.0f - progress) * (1.0f - progress);
        this.quadSize = this.baseScale + (this.maxScale - this.baseScale) * easeOut;
        this.alpha = Math.max(0.0f, 1.0f - progress);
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
            return new RailgunRingParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
