package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.EnhancedElectrocuteProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public class EnhancedElectrocuteRenderer extends EntityRenderer<EnhancedElectrocuteProjectile> {
    private static final ResourceLocation SOLID =
            new ResourceLocation("irons_spellbooks", "textures/entity/electric_beams/solid.png");

    public EnhancedElectrocuteRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(EnhancedElectrocuteProjectile entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(EnhancedElectrocuteProjectile entity, float yaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        if (entity.getOwner() == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.0D, entity.getEyeHeight() * 0.5D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getOwner().getYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getOwner().getXRot()));
        PoseStack.Pose pose = poseStack.last();

        if (entity.getAge() % 2 == 0 && !Minecraft.getInstance().isPaused()) {
            entity.generateLightningBeams();
        }
        List<Vec3> segments = entity.getBeamCache();

        float width = 0.25F;
        VertexConsumer translucent = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(getTextureLocation(entity)));
        for (int i = 0; i < segments.size() - 1; i += 2) {
            Vec3 from = segments.get(i);
            Vec3 to = segments.get(i + 1);
            drawHull(from, to, width, width, pose, translucent, 0, 156, 255, 30);
            drawHull(from, to, width * 0.55F, width * 0.55F, pose, translucent, 0, 226, 255, 30);
        }

        VertexConsumer core = bufferSource.getBuffer(RenderType.energySwirl(getTextureLocation(entity), 0, 0));
        for (int i = 0; i < segments.size() - 1; i += 2) {
            Vec3 from = segments.get(i);
            Vec3 to = segments.get(i + 1);
            drawHull(from, to, width * 0.2F, width * 0.2F, pose, core, 255, 255, 255, 255);
        }

        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, bufferSource, light);
    }

    private void drawHull(Vec3 from, Vec3 to, float width, float height, PoseStack.Pose pose,
                          VertexConsumer consumer, int r, int g, int b, int a) {
        drawQuad(from.subtract(0, height * 0.5F, 0), to.subtract(0, height * 0.5F, 0), width, 0, pose, consumer, r, g, b, a);
        drawQuad(from.add(0, height * 0.5F, 0), to.add(0, height * 0.5F, 0), width, 0, pose, consumer, r, g, b, a);
        drawQuad(from.subtract(width * 0.5F, 0, 0), to.subtract(width * 0.5F, 0, 0), 0, height, pose, consumer, r, g, b, a);
        drawQuad(from.add(width * 0.5F, 0, 0), to.add(width * 0.5F, 0, 0), 0, height, pose, consumer, r, g, b, a);
    }

    private void drawQuad(Vec3 from, Vec3 to, float width, float height, PoseStack.Pose pose,
                          VertexConsumer consumer, int r, int g, int b, int a) {
        Matrix4f poseMatrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();
        float hw = width * 0.5F;
        float hh = height * 0.5F;

        consumer.vertex(poseMatrix, (float) from.x - hw, (float) from.y - hh, (float) from.z)
                .color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normalMatrix, 0f, 1f, 0f).endVertex();
        consumer.vertex(poseMatrix, (float) from.x + hw, (float) from.y + hh, (float) from.z)
                .color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normalMatrix, 0f, 1f, 0f).endVertex();
        consumer.vertex(poseMatrix, (float) to.x + hw, (float) to.y + hh, (float) to.z)
                .color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normalMatrix, 0f, 1f, 0f).endVertex();
        consumer.vertex(poseMatrix, (float) to.x - hw, (float) to.y - hh, (float) to.z)
                .color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normalMatrix, 0f, 1f, 0f).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(EnhancedElectrocuteProjectile entity) {
        return SOLID;
    }
}
