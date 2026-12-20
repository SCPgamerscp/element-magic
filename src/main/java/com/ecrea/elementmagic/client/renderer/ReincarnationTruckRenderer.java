package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.ReincarnationTruckEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 3D Japanese White Box Truck Renderer (幅 3.0 × 高さ 3.5 × 長さ 8.0 ブロック):
 * - Flat cab-over Japanese commercial truck (Isuzu/Hino style)
 * - White corrugated cargo box with blue/red Japanese stripe, side rails, rear taillights
 * - Dark windshield & side windows, chrome front grille & bumper, green Japanese commercial plate (緑ナンバー)
 * - Blinding glowing headlights + volumetric additive headlight beams cutting forward
 * - 6 rotating 3D wheels with black tires and silver rims
 * - Spinning golden summoning magic circle at the spawn gate
 * - Blinding white-gold "Reincarnation Flash" (転生フラッシュ) sphere on impact
 */
@OnlyIn(Dist.CLIENT)
public class ReincarnationTruckRenderer extends EntityRenderer<ReincarnationTruckEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation("minecraft", "textures/misc/white.png");

    public ReincarnationTruckRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ReincarnationTruckEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ReincarnationTruckEntity entity, float yaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        Vec3 dir = entity.getTravelDir();
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float truckYaw = (float) (Mth.atan2(dir.x, dir.z) * (180.0D / Math.PI));
        float truckPitch = (float) (Mth.atan2(dir.y, horiz) * (180.0D / Math.PI));
        float time = entity.tickCount + partialTicks;

        // === 1. Summoning Magic Circle at Spawn Gate (first 34 ticks) ===
        int age = entity.getAge();
        if (age < ReincarnationTruckEntity.PORTAL_DURATION_TICKS) {
            Vec3 portal = entity.getPortalOrigin();
            double ox = portal.x - Mth.lerp(partialTicks, entity.xo, entity.getX());
            double oy = portal.y - Mth.lerp(partialTicks, entity.yo, entity.getY());
            double oz = portal.z - Mth.lerp(partialTicks, entity.zo, entity.getZ());

            float pProgress = (age + partialTicks) / (float) ReincarnationTruckEntity.PORTAL_DURATION_TICKS;
            float pAlpha = Mth.clamp(1.0F - pProgress * pProgress, 0.0F, 1.0F);
            float pScale = Mth.clamp((age + partialTicks) / 5.0F, 0.1F, 1.0F);

            poseStack.pushPose();
            poseStack.translate(ox, oy + 1.85D, oz);
            poseStack.mulPose(Axis.YP.rotationDegrees(truckYaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-truckPitch));
            drawSummoningMagicCircle(poseStack, bufferSource, 4.1F * pScale, time, pAlpha);
            poseStack.popPose();
        }

        // === 2. 3D Japanese Box Truck Body (local +Z = forward, +Y = up, X = width) ===
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(truckYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-truckPitch));

        // Subtle engine vibration & emerge scale
        float emergeScale = Mth.clamp((age + partialTicks) / 3.0F, 0.2F, 1.0F);
        float vibY = Mth.sin(time * 2.4F) * 0.025F;
        poseStack.translate(0.0F, vibY, 0.0F);
        poseStack.scale(emergeScale, emergeScale, emergeScale);

        VertexConsumer solidVc = bufferSource.getBuffer(RenderType.entitySolid(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();

        // -- Undercarriage dark steel chassis (length 7.6, width 2.2) --
        drawShadedBox(solidVc, mat, norm, -1.10F, 0.45F, -3.85F, 1.10F, 0.92F, 3.75F, 0.14F, 0.15F, 0.18F, packedLight);
        // Fuel tank & battery box on sides
        drawShadedBox(solidVc, mat, norm, -1.35F, 0.48F, -0.35F, -1.05F, 0.90F, 0.95F, 0.22F, 0.24F, 0.27F, packedLight);
        drawShadedBox(solidVc, mat, norm, 1.05F, 0.48F, -0.25F, 1.35F, 0.90F, 0.85F, 0.20F, 0.22F, 0.25F, packedLight);

        // -- White Aluminum Cargo Box (荷台・箱車: width 3.0, height 2.55, z: -4.0 .. +1.55) --
        drawShadedBox(solidVc, mat, norm, -1.50F, 0.95F, -4.00F, 1.50F, 3.50F, 1.55F, 0.95F, 0.96F, 0.98F, packedLight);
        // Metallic silver corner & top/bottom trim rails
        drawShadedBox(solidVc, mat, norm, -1.53F, 0.92F, -4.02F, 1.53F, 1.06F, 1.57F, 0.72F, 0.75F, 0.80F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.53F, 3.40F, -4.02F, 1.53F, 3.53F, 1.57F, 0.78F, 0.81F, 0.86F, packedLight);
        // Japanese delivery truck iconic blue & red side stripe
        drawShadedBox(solidVc, mat, norm, -1.52F, 1.85F, -3.96F, 1.52F, 2.18F, 1.50F, 0.12F, 0.36F, 0.78F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.525F, 2.20F, -3.96F, 1.525F, 2.30F, 1.50F, 0.88F, 0.18F, 0.18F, packedLight);
        // Rear cargo double-door seam & lock bars
        drawShadedBox(solidVc, mat, norm, -0.04F, 1.06F, -4.03F, 0.04F, 3.40F, -3.99F, 0.55F, 0.58F, 0.62F, packedLight);
        drawShadedBox(solidVc, mat, norm, -0.45F, 1.15F, -4.04F, -0.37F, 3.30F, -4.00F, 0.65F, 0.68F, 0.72F, packedLight);
        drawShadedBox(solidVc, mat, norm, 0.37F, 1.15F, -4.04F, 0.45F, 3.30F, -4.00F, 0.65F, 0.68F, 0.72F, packedLight);
        // Rear steel bumper & mudflaps
        drawShadedBox(solidVc, mat, norm, -1.42F, 0.42F, -4.05F, 1.42F, 0.72F, -3.85F, 0.18F, 0.19F, 0.22F, packedLight);

        // -- Flat-Faced Japanese Cab-Over Front Cab (運転席: width 2.84, z: +1.68 .. +3.92) --
        drawShadedBox(solidVc, mat, norm, -1.42F, 0.90F, 1.68F, 1.42F, 3.12F, 3.92F, 0.96F, 0.97F, 0.99F, packedLight);
        // Roof wind deflector (エアデフレクター)
        drawShadedBox(solidVc, mat, norm, -1.32F, 3.12F, 1.68F, 1.32F, 3.48F, 2.60F, 0.92F, 0.94F, 0.97F, packedLight);
        // Dark tinted wide front windshield (フロントガラス)
        drawShadedBox(solidVc, mat, norm, -1.28F, 1.98F, 3.88F, 1.28F, 2.94F, 3.96F, 0.10F, 0.16F, 0.26F, packedLight);
        // Side cab windows (左右ドア窓)
        drawShadedBox(solidVc, mat, norm, -1.45F, 1.98F, 2.25F, -1.39F, 2.86F, 3.68F, 0.10F, 0.16F, 0.26F, packedLight);
        drawShadedBox(solidVc, mat, norm, 1.39F, 1.98F, 2.25F, 1.45F, 2.86F, 3.68F, 0.10F, 0.16F, 0.26F, packedLight);
        // Chrome front radiator grille (フロントグリル)
        drawShadedBox(solidVc, mat, norm, -1.10F, 1.18F, 3.90F, 1.10F, 1.82F, 3.97F, 0.22F, 0.24F, 0.28F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.02F, 1.64F, 3.93F, 1.02F, 1.72F, 3.99F, 0.85F, 0.88F, 0.92F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.02F, 1.44F, 3.93F, 1.02F, 1.52F, 3.99F, 0.85F, 0.88F, 0.92F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.02F, 1.24F, 3.93F, 1.02F, 1.32F, 3.99F, 0.85F, 0.88F, 0.92F, packedLight);
        // Heavy chrome/dark front bumper (フロントバンパー)
        drawShadedBox(solidVc, mat, norm, -1.48F, 0.56F, 3.72F, 1.48F, 1.06F, 4.04F, 0.78F, 0.82F, 0.86F, packedLight);
        // Iconic Japanese Green Commercial License Plate (緑ナンバー!)
        drawShadedBox(solidVc, mat, norm, -0.34F, 0.66F, 4.02F, 0.34F, 0.94F, 4.07F, 0.08F, 0.48F, 0.18F, packedLight);
        // Side mirrors (サイドミラー)
        drawShadedBox(solidVc, mat, norm, -1.78F, 2.05F, 3.55F, -1.58F, 2.62F, 3.78F, 0.16F, 0.17F, 0.20F, packedLight);
        drawShadedBox(solidVc, mat, norm, 1.58F, 2.05F, 3.55F, 1.78F, 2.62F, 3.78F, 0.16F, 0.17F, 0.20F, packedLight);
        drawShadedBox(solidVc, mat, norm, -1.68F, 2.58F, 3.60F, -1.40F, 2.66F, 3.72F, 0.14F, 0.15F, 0.18F, packedLight);
        drawShadedBox(solidVc, mat, norm, 1.40F, 2.58F, 3.60F, 1.68F, 2.66F, 3.72F, 0.14F, 0.15F, 0.18F, packedLight);

        // -- 6 Rotating Wheels (Front pair + Rear dual-axle 4 wheels) --
        float wheelSpin = time * 48.0F;
        float[] wheelZ = {2.75F, -1.65F, -2.95F};
        for (float wz : wheelZ) {
            drawWheel(poseStack, bufferSource, -1.42F, 0.52F, wz, wheelSpin, packedLight);
            drawWheel(poseStack, bufferSource, 1.42F, 0.52F, wz, wheelSpin, packedLight);
        }

        // === 3. Glowing Emissive Headlights, Volumetric Headlight Beams & Taillights ===
        VertexConsumer glowVc = bufferSource.getBuffer(RenderType.lightning());
        mat = poseStack.last().pose();

        // Blinding white-yellow headlights on front bumper
        drawGlowBox(glowVc, mat, -1.34F, 0.66F, 3.98F, -0.82F, 0.98F, 4.10F, 1.00F, 0.98F, 0.85F, 0.98F);
        drawGlowBox(glowVc, mat, 0.82F, 0.66F, 3.98F, 1.34F, 0.98F, 4.10F, 1.00F, 0.98F, 0.85F, 0.98F);
        // Amber turn-signal / roof marker lights
        drawGlowBox(glowVc, mat, -1.44F, 0.68F, 3.95F, -1.34F, 0.94F, 4.08F, 1.00F, 0.62F, 0.10F, 0.90F);
        drawGlowBox(glowVc, mat, 1.34F, 0.68F, 3.95F, 1.44F, 0.94F, 4.08F, 1.00F, 0.62F, 0.10F, 0.90F);
        // Rear glowing red brake/taillights
        drawGlowBox(glowVc, mat, -1.36F, 0.52F, -4.09F, -0.86F, 0.70F, -4.00F, 1.00F, 0.12F, 0.10F, 0.95F);
        drawGlowBox(glowVc, mat, 0.86F, 0.52F, -4.09F, 1.36F, 0.70F, -4.00F, 1.00F, 0.12F, 0.10F, 0.95F);

        // Two blinding volumetric headlight cones cutting 9.5 blocks ahead!
        drawHeadlightBeam(glowVc, mat, -1.08F, 0.82F, 4.08F, 9.5F, 0.30F, 2.25F);
        drawHeadlightBeam(glowVc, mat, 1.08F, 0.82F, 4.08F, 9.5F, 0.30F, 2.25F);

        // === 4. "Reincarnation Flash" (転生フラッシュ) Expanding Blinding White-Gold Sphere on Hit ===
        int flashTicks = entity.getFlashTicks();
        if (flashTicks > 0) {
            float fNorm = (flashTicks - partialTicks) / 12.0F;
            float fAlpha = Mth.clamp(fNorm, 0.0F, 1.0F);
            float fRadius = 3.5F + (1.0F - fAlpha) * 11.0F;
            drawAdditiveFlashSphere(glowVc, mat, 0.0F, 1.75F, 3.2F, fRadius, 1.00F, 1.00F, 0.95F, 0.85F * fAlpha);
            drawAdditiveFlashSphere(glowVc, mat, 0.0F, 1.75F, 3.2F, fRadius * 1.30F, 1.00F, 0.92F, 0.55F, 0.45F * fAlpha);
        }

        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, bufferSource, packedLight);
    }

    private static void drawWheel(PoseStack poseStack, MultiBufferSource bufferSource,
                                  float cx, float cy, float cz, float spinDeg, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(cx, cy, cz);
        poseStack.mulPose(Axis.XP.rotationDegrees(spinDeg));

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entitySolid(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();

        // Black rubber tire
        drawShadedBox(vc, mat, norm, -0.22F, -0.52F, -0.52F, 0.22F, 0.52F, 0.52F, 0.09F, 0.09F, 0.10F, packedLight);
        // Silver hubcap/rim
        drawShadedBox(vc, mat, norm, -0.24F, -0.26F, -0.26F, 0.24F, 0.26F, 0.26F, 0.72F, 0.75F, 0.78F, packedLight);

        poseStack.popPose();
    }

    private static void drawHeadlightBeam(VertexConsumer vc, Matrix4f mat,
                                          float x, float y, float z, float len, float r0, float r1) {
        for (int i = 0; i < 4; i++) {
            float ang = i * ((float) Math.PI / 4.0F);
            float c = Mth.cos(ang), s = Mth.sin(ang);
            vc.vertex(mat, x - c * r0, y - s * r0, z).color(1.0F, 0.98F, 0.86F, 0.55F).endVertex();
            vc.vertex(mat, x + c * r0, y + s * r0, z).color(1.0F, 0.98F, 0.86F, 0.55F).endVertex();
            vc.vertex(mat, x + c * r1, y + s * r1, z + len).color(1.0F, 0.98F, 0.86F, 0.0F).endVertex();
            vc.vertex(mat, x - c * r1, y - s * r1, z + len).color(1.0F, 0.98F, 0.86F, 0.0F).endVertex();
        }
    }

    /**
     * Draws a spinning golden summoning magic circle in the XY plane facing +Z.
     */
    private static void drawSummoningMagicCircle(PoseStack poseStack, MultiBufferSource bufferSource,
                                                 float radius, float time, float alpha) {
        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());

        // Outer rotating golden ring + inner ring
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(time * 4.5F));
        Matrix4f mat = poseStack.last().pose();
        drawCircleXY(vc, mat, radius, radius * 0.06F, 48, 1.00F, 0.86F, 0.30F, 0.90F * alpha);
        drawCircleXY(vc, mat, radius * 0.82F, radius * 0.035F, 48, 1.00F, 0.97F, 0.75F, 0.80F * alpha);

        // 6-pointed summoning star (two opposing equilateral triangles)
        for (int tri = 0; tri < 2; tri++) {
            float offset = tri * ((float) Math.PI / 3.0F);
            for (int k = 0; k < 3; k++) {
                float a0 = offset + k * (2.0F * (float) Math.PI / 3.0F);
                float a1 = offset + (k + 1) * (2.0F * (float) Math.PI / 3.0F);
                drawLineQuadXY(vc, mat,
                        Mth.cos(a0) * radius * 0.82F, Mth.sin(a0) * radius * 0.82F,
                        Mth.cos(a1) * radius * 0.82F, Mth.sin(a1) * radius * 0.82F,
                        radius * 0.03F, 1.00F, 0.90F, 0.45F, 0.85F * alpha);
            }
        }
        poseStack.popPose();

        // Counter-rotating inner radiant core disk
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(-time * 6.0F));
        mat = poseStack.last().pose();
        drawCircleXY(vc, mat, radius * 0.46F, radius * 0.04F, 36, 1.00F, 1.00F, 0.92F, 0.85F * alpha);
        poseStack.popPose();
    }

    private static void drawCircleXY(VertexConsumer vc, Matrix4f mat, float r, float halfW,
                                     int segs, float cr, float cg, float cb, float ca) {
        float rIn = Math.max(0.05F, r - halfW);
        float rOut = r + halfW;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (2.0D * Math.PI * i / segs);
            float a1 = (float) (2.0D * Math.PI * (i + 1) / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            vc.vertex(mat, rIn * c0, rIn * s0, 0.0F).color(cr, cg, cb, ca).endVertex();
            vc.vertex(mat, rOut * c0, rOut * s0, 0.0F).color(cr, cg, cb, ca).endVertex();
            vc.vertex(mat, rOut * c1, rOut * s1, 0.0F).color(cr, cg, cb, ca).endVertex();
            vc.vertex(mat, rIn * c1, rIn * s1, 0.0F).color(cr, cg, cb, ca).endVertex();
        }
    }

    private static void drawLineQuadXY(VertexConsumer vc, Matrix4f mat,
                                       float x0, float y0, float x1, float y1, float halfW,
                                       float r, float g, float b, float a) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1.0E-4F) return;
        float nx = -dy / len * halfW;
        float ny = dx / len * halfW;
        vc.vertex(mat, x0 - nx, y0 - ny, 0.0F).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0 + nx, y0 + ny, 0.0F).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1 + nx, y1 + ny, 0.0F).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1 - nx, y1 - ny, 0.0F).color(r, g, b, a).endVertex();
    }

    private static void drawAdditiveFlashSphere(VertexConsumer vc, Matrix4f mat,
                                                float cx, float cy, float cz, float radius,
                                                float r, float g, float b, float a) {
        int latBands = 10, lonBands = 16;
        for (int lat = 0; lat < latBands; lat++) {
            float t0 = (float) (Math.PI * lat / latBands);
            float t1 = (float) (Math.PI * (lat + 1) / latBands);
            float st0 = Mth.sin(t0), ct0 = Mth.cos(t0);
            float st1 = Mth.sin(t1), ct1 = Mth.cos(t1);
            for (int lon = 0; lon < lonBands; lon++) {
                float p0 = (float) (2.0D * Math.PI * lon / lonBands);
                float p1 = (float) (2.0D * Math.PI * (lon + 1) / lonBands);
                float sp0 = Mth.sin(p0), cp0 = Mth.cos(p0);
                float sp1 = Mth.sin(p1), cp1 = Mth.cos(p1);
                vc.vertex(mat, cx + radius * st0 * cp0, cy + radius * ct0, cz + radius * st0 * sp0).color(r, g, b, a).endVertex();
                vc.vertex(mat, cx + radius * st1 * cp0, cy + radius * ct1, cz + radius * st1 * sp0).color(r, g, b, a).endVertex();
                vc.vertex(mat, cx + radius * st1 * cp1, cy + radius * ct1, cz + radius * st1 * sp1).color(r, g, b, a).endVertex();
                vc.vertex(mat, cx + radius * st0 * cp1, cy + radius * ct0, cz + radius * st0 * sp1).color(r, g, b, a).endVertex();
            }
        }
    }

    private static void drawGlowBox(VertexConsumer vc, Matrix4f mat,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    float r, float g, float b, float a) {
        // Front (+Z) & Back (-Z)
        vc.vertex(mat, x0, y0, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y0, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y1, z1).color(r, g, b, a).endVertex();

        vc.vertex(mat, x1, y0, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y1, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z0).color(r, g, b, a).endVertex();

        // Left (-X) & Right (+X)
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y0, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y1, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y1, z0).color(r, g, b, a).endVertex();

        vc.vertex(mat, x1, y0, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y0, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
    }

    /**
     * Draws a solid 3D box with clean directional shading per face so truck panels have crisp depth.
     */
    private static void drawShadedBox(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                      float x0, float y0, float z0, float x1, float y1, float z1,
                                      float r, float g, float b, int light) {
        int fullLight = Math.max(light, LightTexture.pack(12, 12));
        // Top (+Y)
        addFace(vc, mat, norm, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, r, g, b, fullLight);
        // Bottom (-Y)
        addFace(vc, mat, norm, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, r * 0.65F, g * 0.65F, b * 0.65F, fullLight);
        // Front (+Z)
        addFace(vc, mat, norm, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, r * 0.95F, g * 0.95F, b * 0.95F, fullLight);
        // Back (-Z)
        addFace(vc, mat, norm, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, r * 0.80F, g * 0.80F, b * 0.80F, fullLight);
        // Right (+X)
        addFace(vc, mat, norm, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, r * 0.88F, g * 0.88F, b * 0.88F, fullLight);
        // Left (-X)
        addFace(vc, mat, norm, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, r * 0.84F, g * 0.84F, b * 0.84F, fullLight);
    }

    private static void addFace(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float nx, float ny, float nz,
                                float r, float g, float b, int light) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, 1.0F).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, 1.0F).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, 1.0F).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, 1.0F).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(ReincarnationTruckEntity entity) {
        return WHITE_TEX;
    }
}
