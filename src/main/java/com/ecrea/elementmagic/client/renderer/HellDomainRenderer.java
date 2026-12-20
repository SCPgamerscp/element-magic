package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.HellDomainEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders the glowing crimson-black infernal dome shell, meridian energy ribs,
 * and overhead rotating hellfire magic circle for 地獄の領域展開 (Hell Domain Expansion).
 */
public class HellDomainRenderer extends EntityRenderer<HellDomainEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation("minecraft", "textures/misc/white.png");

    public HellDomainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(HellDomainEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(HellDomainEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float age = entity.getAge() + partialTick;
        float duration = Math.max(1.0F, entity.getDuration());

        // Smooth expand-in over first 18 ticks, fade-out over last 25 ticks
        float expand = Mth.clamp(age / 18.0F, 0.05F, 1.0F);
        float fadeOut = Mth.clamp((duration - age) / 25.0F, 0.0F, 1.0F);
        float alphaScale = Math.min(1.0F, age / 10.0F) * fadeOut;
        if (alphaScale <= 0.01F) {
            return;
        }

        float radius = entity.getRadius() * expand;
        float pulse = 0.85F + 0.15F * Mth.sin(age * 0.12F);

        poseStack.pushPose();
        Matrix4f mat = poseStack.last().pose();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.beaconBeam(WHITE_TEX, true));

        // 1. Translucent crimson dome hemisphere shell (visible from inside and outside)
        int latSteps = 10;
        int lonSteps = 32;
        for (int lat = 0; lat < latSteps; lat++) {
            float phi0 = (float) (lat * (Math.PI * 0.5D) / latSteps);
            float phi1 = (float) ((lat + 1) * (Math.PI * 0.5D) / latSteps);
            float y0 = radius * Mth.sin(phi0);
            float r0 = radius * Mth.cos(phi0);
            float y1 = radius * Mth.sin(phi1);
            float r1 = radius * Mth.cos(phi1);

            float bandAlpha = (0.09F + 0.05F * (1.0F - (float) lat / latSteps)) * alphaScale * pulse;
            int a = (int) (bandAlpha * 255.0F);
            int cr = 185;
            int cg = 18 + (lat * 4);
            int cb = 12;

            for (int lon = 0; lon < lonSteps; lon++) {
                float th0 = (float) (lon * Math.PI * 2.0D / lonSteps);
                float th1 = (float) ((lon + 1) * Math.PI * 2.0D / lonSteps);

                float x00 = r0 * Mth.cos(th0), z00 = r0 * Mth.sin(th0);
                float x01 = r0 * Mth.cos(th1), z01 = r0 * Mth.sin(th1);
                float x10 = r1 * Mth.cos(th0), z10 = r1 * Mth.sin(th0);
                float x11 = r1 * Mth.cos(th1), z11 = r1 * Mth.sin(th1);

                // Outer face
                quad(vc, mat, x00, y0, z00, x01, y0, z01, x11, y1, z11, x10, y1, z10, cr, cg, cb, a);
                // Inner face
                quad(vc, mat, x10, y1, z10, x11, y1, z11, x01, y0, z01, x00, y0, z00, cr, cg, cb, a);
            }
        }

        // 2. Blazing horizontal latitude rings (ground ring + mid ring + apex ring)
        float[] ringHeights = {0.02F, 0.35F, 0.72F};
        for (float hFrac : ringHeights) {
            float phi = hFrac * (float) (Math.PI * 0.5D);
            float ry = radius * Mth.sin(phi);
            float rr = radius * Mth.cos(phi);
            float thick = 0.85F;
            int ra = (int) (0.42F * alphaScale * pulse * 255.0F);
            for (int lon = 0; lon < lonSteps; lon++) {
                float th0 = (float) (lon * Math.PI * 2.0D / lonSteps);
                float th1 = (float) ((lon + 1) * Math.PI * 2.0D / lonSteps);
                float x0 = rr * Mth.cos(th0), z0 = rr * Mth.sin(th0);
                float x1 = rr * Mth.cos(th1), z1 = rr * Mth.sin(th1);
                quad(vc, mat, x0, ry - thick, z0, x1, ry - thick, z1, x1, ry + thick, z1, x0, ry + thick, z0, 255, 70, 20, ra);
                quad(vc, mat, x0, ry + thick, z0, x1, ry + thick, z1, x1, ry - thick, z1, x0, ry - thick, z0, 255, 70, 20, ra);
            }
        }

        // 3. Rotating infernal magic ring near the sky apex
        float skyY = radius * 0.88F;
        float skyR = radius * 0.36F;
        float rot = age * 0.015F;
        int ma = (int) (0.50F * alphaScale * pulse * 255.0F);
        int hexSides = 6;
        for (int i = 0; i < hexSides; i++) {
            float a0 = rot + (float) (i * Math.PI * 2.0D / hexSides);
            float a1 = rot + (float) (((i + 2) % hexSides) * Math.PI * 2.0D / hexSides);
            float sx0 = skyR * Mth.cos(a0), sz0 = skyR * Mth.sin(a0);
            float sx1 = skyR * Mth.cos(a1), sz1 = skyR * Mth.sin(a1);
            float dx = sx1 - sx0, dz = sz1 - sz0;
            float len = Math.max(0.001F, Mth.sqrt(dx * dx + dz * dz));
            float nx = -dz / len * 1.1F;
            float nz = dx / len * 1.1F;
            quad(vc, mat,
                    sx0 - nx, skyY, sz0 - nz,
                    sx0 + nx, skyY, sz0 + nz,
                    sx1 + nx, skyY, sz1 + nz,
                    sx1 - nx, skyY, sz1 - nz,
                    255, 45, 15, ma);
            quad(vc, mat,
                    sx1 - nx, skyY, sz1 - nz,
                    sx1 + nx, skyY, sz1 + nz,
                    sx0 + nx, skyY, sz0 + nz,
                    sx0 - nx, skyY, sz0 - nz,
                    255, 45, 15, ma);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void quad(VertexConsumer vc, Matrix4f mat,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(HellDomainEntity entity) {
        return WHITE_TEX;
    }
}
