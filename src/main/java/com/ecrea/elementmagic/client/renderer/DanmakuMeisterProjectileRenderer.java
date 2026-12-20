package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.DanmakuMeisterProjectile;
import com.ecrea.elementmagic.entity.projectile.ScarletMeisterProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.redspace.ironsspellbooks.render.RenderHelper;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class DanmakuMeisterProjectileRenderer extends EntityRenderer<DanmakuMeisterProjectile> {
    private static final ResourceLocation BUBBLE_TEXTURE =
            new ResourceLocation(ElementMagicMod.MOD_ID, "textures/entity/scarlet_meister_bubble.png");
    private static final ResourceLocation MENTOS_TEXTURE =
            new ResourceLocation(ElementMagicMod.MOD_ID, "textures/entity/scarlet_meister_mentos.png");
    private static final ResourceLocation BALL_TEXTURE =
            new ResourceLocation(ElementMagicMod.MOD_ID, "textures/entity/scarlet_meister_ball.png");

    public DanmakuMeisterProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(DanmakuMeisterProjectile entity, float yaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        poseStack.pushPose();
        float scale = entity.getVisualScale();
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        renderSprite(poseStack, bufferSource, getTextureLocation(entity), entity.getBulletColor().rgb());
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, bufferSource, light);
    }

    private static void renderSprite(PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation texture, int rgb) {
        Pose pose = poseStack.last();
        Matrix4f poseMatrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();
        VertexConsumer consumer = bufferSource.getBuffer(RenderHelper.CustomerRenderType.magic(texture));
        vertex(poseMatrix, normalMatrix, consumer, -0.5f, -0.5f, 0.0f, 0.0f, 1.0f, rgb);
        vertex(poseMatrix, normalMatrix, consumer, 0.5f, -0.5f, 0.0f, 1.0f, 1.0f, rgb);
        vertex(poseMatrix, normalMatrix, consumer, 0.5f, 0.5f, 0.0f, 1.0f, 0.0f, rgb);
        vertex(poseMatrix, normalMatrix, consumer, -0.5f, 0.5f, 0.0f, 0.0f, 0.0f, rgb);
    }

    private static void vertex(Matrix4f matrix, Matrix3f normals, VertexConsumer builder,
                               float x, float y, float z, float u, float v, int rgb) {
        builder.vertex(matrix, x, y, z)
                .color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normals, 0.0f, 1.0f, 0.0f)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(DanmakuMeisterProjectile entity) {
        ScarletMeisterProjectile.BulletType type = entity.getBulletType();
        return switch (type) {
            case BUBBLE -> BUBBLE_TEXTURE;
            case MENTOS -> MENTOS_TEXTURE;
            case BALL -> BALL_TEXTURE;
        };
    }
}
