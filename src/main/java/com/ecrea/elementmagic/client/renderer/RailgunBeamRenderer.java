package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.RailgunBeamEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * レールガンのビーム状の尾（白熱コア・シアン電磁層・外周ハロー・二重螺旋スパークリボン）を描画するレンダラー。
 */
public class RailgunBeamRenderer extends EntityRenderer<RailgunBeamEntity> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/misc/white.png");

    public RailgunBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RailgunBeamEntity entity, float yaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Vec3 start = entity.position();
        Vec3 end = entity.getEndPos();
        Vec3 diff = end.subtract(start);
        double length = diff.length();
        if (length < 0.05D) return;

        float fadeProgress = entity.getFadeProgress(partialTick);
        float alphaScale = Math.max(0.0f, 1.0f - fadeProgress * fadeProgress);
        float radiusScale = Math.max(0.08f, 1.0f - fadeProgress * 0.85f);
        if (alphaScale <= 0.01f) return;

        Vec3 dir = diff.scale(1.0D / length);
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float beamYaw = (float) (Math.atan2(dir.x, dir.z) * (180.0 / Math.PI));
        float beamPitch = (float) (Math.atan2(dir.y, horiz) * (180.0 / Math.PI));

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(beamYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-beamPitch));

        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();
        float len = (float) length;

        // 1) 白熱コア（内芯）
        drawBeamCross(vc, mat, len, 0.16f * radiusScale, 1.0f, 1.0f, 1.0f, 0.95f * alphaScale);

        // 2) 電磁シアンビーム本体
        drawBeamCross(vc, mat, len, 0.40f * radiusScale, 0.25f, 0.92f, 1.0f, 0.70f * alphaScale);

        // 3) 外周ブルーハロー
        drawBeamCross(vc, mat, len, 0.72f * radiusScale, 0.10f, 0.55f, 1.0f, 0.28f * alphaScale);

        // 4) ビーム周囲に巻き付く二重螺旋の電磁リボン
        float timePhase = (entity.tickCount + partialTick) * 0.55f;
        drawHelixRibbon(vc, mat, len, 0.58f * radiusScale, 0.08f * radiusScale, timePhase, 0.55f, 0.97f, 1.0f, 0.80f * alphaScale);
        drawHelixRibbon(vc, mat, len, 0.58f * radiusScale, 0.08f * radiusScale, timePhase + (float) Math.PI, 0.25f, 0.80f, 1.0f, 0.65f * alphaScale);

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawBeamCross(VertexConsumer vc, Matrix4f mat, float length, float radius,
                                      float r, float g, float b, float a) {
        // 4枚の交差プレーン（0°, 45°, 90°, 135°）でどの角度からも太いビームに見えるようにする
        for (int i = 0; i < 4; i++) {
            double angle = i * (Math.PI / 4.0);
            float cos = (float) Math.cos(angle) * radius;
            float sin = (float) Math.sin(angle) * radius;
            // 発射点側はやや細め、先端側にかけて力強いエネルギーの尾
            float startFactor = 0.72f;
            addDoubleSidedQuad(
                    vc, mat,
                    -cos * startFactor, -sin * startFactor, 0.0f,
                    cos * startFactor, sin * startFactor, 0.0f,
                    cos, sin, length,
                    -cos, -sin, length,
                    r, g, b, a * 0.65f,
                    r, g, b, a
            );
        }
    }

    private static void drawHelixRibbon(VertexConsumer vc, Matrix4f mat, float length, float orbitRadius,
                                        float ribbonHalfWidth, float phase,
                                        float r, float g, float b, float a) {
        int segments = Math.min(180, Math.max(12, (int) (length * 2.2f)));
        float dz = length / segments;
        float twistPerBlock = 1.15f;

        for (int i = 0; i < segments; i++) {
            float z0 = i * dz;
            float z1 = (i + 1) * dz;
            float a0 = z0 * twistPerBlock - phase;
            float a1 = z1 * twistPerBlock - phase;

            float cx0 = (float) Math.cos(a0) * orbitRadius;
            float cy0 = (float) Math.sin(a0) * orbitRadius;
            float cx1 = (float) Math.cos(a1) * orbitRadius;
            float cy1 = (float) Math.sin(a1) * orbitRadius;

            float nx0 = -(float) Math.sin(a0) * ribbonHalfWidth;
            float ny0 = (float) Math.cos(a0) * ribbonHalfWidth;
            float nx1 = -(float) Math.sin(a1) * ribbonHalfWidth;
            float ny1 = (float) Math.cos(a1) * ribbonHalfWidth;

            float t0 = (float) i / segments;
            float t1 = (float) (i + 1) / segments;
            float alpha0 = a * (0.35f + 0.65f * t0);
            float alpha1 = a * (0.35f + 0.65f * t1);

            addDoubleSidedQuad(
                    vc, mat,
                    cx0 - nx0, cy0 - ny0, z0,
                    cx0 + nx0, cy0 + ny0, z0,
                    cx1 + nx1, cy1 + ny1, z1,
                    cx1 - nx1, cy1 - ny1, z1,
                    r, g, b, alpha0,
                    r, g, b, alpha1
            );
        }
    }

    private static void addDoubleSidedQuad(VertexConsumer vc, Matrix4f mat,
                                           float x1, float y1, float z1,
                                           float x2, float y2, float z2,
                                           float x3, float y3, float z3,
                                           float x4, float y4, float z4,
                                           float r0, float g0, float b0, float a0,
                                           float r1, float g1, float b1, float a1) {
        vc.vertex(mat, x1, y1, z1).color(r0, g0, b0, a0).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r0, g0, b0, a0).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r1, g1, b1, a1).endVertex();
        vc.vertex(mat, x4, y4, z4).color(r1, g1, b1, a1).endVertex();

        vc.vertex(mat, x4, y4, z4).color(r1, g1, b1, a1).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r1, g1, b1, a1).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r0, g0, b0, a0).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r0, g0, b0, a0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(RailgunBeamEntity entity) {
        return TEXTURE;
    }
}
