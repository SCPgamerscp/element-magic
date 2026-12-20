package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.RailgunIronBlockProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 電磁加速された鉄ブロックと電撃オーラを描画するレールガン用レンダラー。
 */
public class RailgunIronBlockRenderer extends EntityRenderer<RailgunIronBlockProjectile> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/block/iron_block.png");
    private final BlockRenderDispatcher blockRenderer;

    public RailgunIronBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(RailgunIronBlockProjectile entity, float yaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        // 飛行方向に合わせる
        Vec3 vel = entity.getDeltaMovement();
        float dirYaw = entity.getYRot();
        float dirPitch = entity.getXRot();
        if (vel.lengthSqr() > 1.0e-5) {
            double horiz = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            dirYaw = (float) (Math.atan2(vel.x, vel.z) * (180.0 / Math.PI));
            dirPitch = (float) (Math.atan2(vel.y, horiz) * (180.0 / Math.PI));
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(dirYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-dirPitch));

        // 1) 高速回転する鉄ブロック本体（フルブライトで帯電発光風に描画）
        poseStack.pushPose();
        float spin = (entity.tickCount + partialTick) * 38.0f;
        poseStack.mulPose(Axis.ZP.rotationDegrees(spin));
        poseStack.scale(0.85f, 0.85f, 0.85f);
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        blockRenderer.renderSingleBlock(
                Blocks.IRON_BLOCK.defaultBlockState(),
                poseStack,
                buffer,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY
        );
        poseStack.popPose();

        // 2) 電磁プラズマの尾（半透明シアン光のビームコーン）
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();
        float rOuter = 0.62f;
        float tailLen = 3.8f;
        // 十字クロスプレーンでシアン電撃の残光を描画
        drawBeamQuad(vc, mat, -rOuter, 0, 0.4f, rOuter, 0, 0.4f, rOuter * 0.25f, 0, -tailLen, -rOuter * 0.25f, 0, -tailLen, 0.35f, 0.90f, 1.0f, 0.65f);
        drawBeamQuad(vc, mat, 0, -rOuter, 0.4f, 0, rOuter, 0.4f, 0, rOuter * 0.25f, -tailLen, 0, -rOuter * 0.25f, -tailLen, 0.35f, 0.90f, 1.0f, 0.65f);

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawBeamQuad(VertexConsumer vc, Matrix4f mat,
                                     float x1, float y1, float z1,
                                     float x2, float y2, float z2,
                                     float x3, float y3, float z3,
                                     float x4, float y4, float z4,
                                     float r, float g, float b, float a) {
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, 0.0f).endVertex();
        vc.vertex(mat, x4, y4, z4).color(r, g, b, 0.0f).endVertex();

        vc.vertex(mat, x4, y4, z4).color(r, g, b, 0.0f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, 0.0f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(RailgunIronBlockProjectile entity) {
        return TEXTURE;
    }
}
