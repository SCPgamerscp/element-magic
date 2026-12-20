package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.entity.projectile.SuperPlasmaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/**
 * 100% Original Super-Ionized Plasma (超電離気体・超プラズマ) Renderer:
 * - Zero BallLightning / cube dependencies: pure procedural volumetric additive plasma rendering
 * - Boiling, organically undulating 5-layer additive plasma sphere (white-hot core -> cyan -> blue -> violet corona)
 * - 6 swirling 3D magnetic plasma flare ribbons wrapping the sphere
 * - 3 gyroscopic magnetic-confinement plasma rings
 * - Crackling 3D surface arcs, forked outward corona lightning tendrils, and inward gravity inflow streams
 * - Post-detonation 200-block expanding additive plasma shockwave dome, equatorial blast ring, and 20 radial bolts
 */
@OnlyIn(Dist.CLIENT)
public class SuperPlasmaRenderer extends EntityRenderer<SuperPlasmaEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation("minecraft", "textures/misc/white.png");

    public SuperPlasmaRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(SuperPlasmaEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(SuperPlasmaEntity entity, float yaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        poseStack.pushPose();

        int age = entity.getAge();
        float time = entity.tickCount + partialTicks;

        if (!entity.isDetonated()) {
            // Smooth 1-second grow-in, plasma breathing pulse, and pre-detonation destabilization
            float growFactor = Mth.clamp((age + partialTicks) / 20.0F, 0.06F, 1.0F);
            float pulse = 1.0F + Mth.sin(time * 0.28F) * 0.03F + Mth.sin(time * 0.71F) * 0.015F;

            int remaining = SuperPlasmaEntity.ACTIVE_DURATION_TICKS - age;
            float instability = remaining < 40 ? (1.0F - remaining / 40.0F) : 0.0F;
            float collapseScale = 1.0F - instability * 0.16F + Mth.sin(time * 2.1F) * instability * 0.07F;

            float radius = (float) SuperPlasmaEntity.PLASMA_RADIUS * growFactor * pulse * collapseScale;
            float turbAmp = 0.035F + instability * 0.055F;

            VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
            Matrix4f baseMat = poseStack.last().pose();

            // === 1. Boiling 5-Layer Additive Plasma Sphere (white-hot core -> cyan -> electric blue -> violet corona) ===
            drawBoilingPlasmaSphere(vc, baseMat, radius * 0.38F, 14, 22, time * 0.14F, turbAmp * 0.5F,
                    1.00F, 1.00F, 1.00F, 0.90F);
            drawBoilingPlasmaSphere(vc, baseMat, radius * 0.58F, 16, 24, -time * 0.11F, turbAmp * 0.85F,
                    0.50F, 0.96F, 1.00F, 0.44F);
            drawBoilingPlasmaSphere(vc, baseMat, radius * 0.80F, 16, 26, time * 0.09F, turbAmp * 1.15F,
                    0.15F, 0.68F, 1.00F, 0.28F);
            drawBoilingPlasmaSphere(vc, baseMat, radius * 0.98F, 16, 26, -time * 0.08F, turbAmp * 1.35F,
                    0.56F, 0.20F, 1.00F, 0.20F);
            drawBoilingPlasmaSphere(vc, baseMat, radius * 1.16F, 14, 20, time * 0.06F, turbAmp * 0.7F,
                    0.34F, 0.14F, 0.95F, 0.085F);

            // === 2. Swirling 3D Magnetic Plasma Flare Ribbons Wrapping the Sphere ===
            for (int f = 0; f < 6; f++) {
                float tiltX = (f * 31.0F) - 75.0F;
                float tiltZ = (f * 47.0F) % 180.0F - 90.0F;
                float spin = time * ((f % 2 == 0 ? 1.0F : -1.0F) * (2.2F + f * 0.35F + instability * 4.0F));
                float flareR = radius * (0.94F + (f % 3) * 0.08F);
                boolean isViolet = (f % 2 == 1);
                drawPlasmaFlareLoop(poseStack, bufferSource, flareR, radius * 0.045F,
                        tiltX, spin, tiltZ, time * 0.15F + f * 1.7F,
                        isViolet ? 0.68F : 0.28F, isViolet ? 0.32F : 0.94F, 1.00F, 0.58F);
            }

            // === 3. 3 Gyroscopic Magnetic-Confinement Plasma Rings ===
            drawPlasmaRing(poseStack, bufferSource, radius * 1.20F, radius * 0.048F,
                    26.0F, time * (2.8F + instability * 5.5F), 14.0F,
                    0.32F, 0.94F, 1.00F, 0.68F);
            drawPlasmaRing(poseStack, bufferSource, radius * 1.32F, radius * 0.038F,
                    -54.0F, -time * (2.2F + instability * 4.8F), 38.0F,
                    0.70F, 0.32F, 1.00F, 0.56F);
            drawPlasmaRing(poseStack, bufferSource, radius * 1.44F, radius * 0.026F,
                    70.0F, time * (1.8F + instability * 4.0F), -40.0F,
                    0.88F, 0.97F, 1.00F, 0.45F);

            // === 4. High-Voltage 3D Crackling Plasma Arcs, Forked Corona Tendrils & Gravity Streams ===
            vc = bufferSource.getBuffer(RenderType.lightning());
            baseMat = poseStack.last().pose();
            long arcSeed = entity.getId() * 31337L + (entity.tickCount / 2);
            Random rng = new Random(arcSeed);

            // 16 rapid surface plasma arcs whipping across the boiling surface
            int surfaceArcs = 16 + (int) (instability * 10);
            for (int i = 0; i < surfaceArcs; i++) {
                Vector3f p0 = randomSpherePoint(rng, radius * 0.98F);
                Vector3f tangent = randomPerpendicular(rng, p0);
                float arcAngle = 0.55F + rng.nextFloat() * 0.95F;
                Vector3f p1 = rotateAroundAxis(p0, tangent, arcAngle);
                boolean isViolet = (i % 3 == 0);
                drawJaggedBolt(vc, baseMat, p0, p1, 7, radius * 0.11F, radius * 0.022F, rng,
                        isViolet ? 0.74F : 0.28F, isViolet ? 0.34F : 0.94F, 1.00F, 0.88F,
                        true, radius * 1.03F, false);
            }

            // 12 outward forked corona discharge tendrils snapping into space (up to ~42 blocks!)
            int coronaBolts = 12 + (int) (instability * 10);
            for (int i = 0; i < coronaBolts; i++) {
                Vector3f dir = randomUnitVector(rng);
                Vector3f start = new Vector3f(dir).mul(radius * 0.76F);
                float reach = radius * (1.32F + rng.nextFloat() * 0.45F + instability * 0.28F);
                Vector3f end = new Vector3f(dir).mul(reach);
                boolean isViolet = (i % 2 == 0);
                drawJaggedBolt(vc, baseMat, start, end, 6, radius * 0.14F, radius * 0.025F, rng,
                        isViolet ? 0.68F : 0.25F, isViolet ? 0.30F : 0.92F, 1.00F, 0.92F,
                        false, 0.0F, true);
            }

            // 10 inward-spiraling gravity plasma streams pulled into the core from surrounding space
            long streamSeed = entity.getId() * 9973L + (entity.tickCount / 3);
            Random streamRng = new Random(streamSeed);
            for (int i = 0; i < 10; i++) {
                Vector3f dir = randomUnitVector(streamRng);
                float outerR = radius * (1.90F + streamRng.nextFloat() * 0.75F);
                Vector3f outer = new Vector3f(dir).mul(outerR);
                Vector3f inner = new Vector3f(dir).mul(radius * 0.85F);
                drawJaggedBolt(vc, baseMat, outer, inner, 5, radius * 0.16F, radius * 0.015F, streamRng,
                        0.45F, 0.85F, 1.00F, 0.48F, false, 0.0F, false);
            }
        } else {
            // === 5. Post-Detonation 200-Block Expanding Plasma Shockwave ===
            float postAge = Math.max(0.0F, (age - SuperPlasmaEntity.ACTIVE_DURATION_TICKS) + partialTicks);
            float progress = Mth.clamp(postAge / (float) SuperPlasmaEntity.SHOCKWAVE_DURATION_TICKS, 0.0F, 1.0F);
            float eased = 1.0F - (1.0F - progress) * (1.0F - progress);

            float currentRadius = (float) (SuperPlasmaEntity.PLASMA_RADIUS
                    + (SuperPlasmaEntity.EXPLOSION_RADIUS - SuperPlasmaEntity.PLASMA_RADIUS) * eased);
            float alpha = Mth.clamp(1.0F - progress, 0.0F, 1.0F);

            VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
            Matrix4f baseMat = poseStack.last().pose();

            // Outer cyan-blue plasma blast dome
            drawBoilingPlasmaSphere(vc, baseMat, currentRadius, 16, 26, time * 0.2F, 0.025F,
                    0.22F, 0.84F, 1.00F, 0.48F * alpha);
            // Mid violet ionized shock shell
            drawBoilingPlasmaSphere(vc, baseMat, currentRadius * 0.90F, 14, 24, -time * 0.18F, 0.02F,
                    0.62F, 0.28F, 1.00F, 0.36F * alpha);
            // Inner blinding white flash sphere
            drawBoilingPlasmaSphere(vc, baseMat, currentRadius * 0.74F, 14, 22, time * 0.12F, 0.015F,
                    0.94F, 0.97F, 1.00F, 0.65F * alpha);

            // Massive equatorial shockwave ring
            drawPlasmaRing(poseStack, bufferSource, currentRadius * 1.05F, currentRadius * 0.075F,
                    0.0F, time * 2.5F, 0.0F,
                    0.50F, 0.95F, 1.00F, 0.88F * alpha);

            // 20 radial high-voltage blast bolts tearing outward across the shockwave
            vc = bufferSource.getBuffer(RenderType.lightning());
            baseMat = poseStack.last().pose();
            Random blastRng = new Random(entity.getId() * 7919L + entity.tickCount);
            for (int i = 0; i < 20; i++) {
                Vector3f dir = randomUnitVector(blastRng);
                Vector3f start = new Vector3f(dir).mul(currentRadius * 0.22F);
                Vector3f end = new Vector3f(dir).mul(currentRadius * 1.08F);
                drawJaggedBolt(vc, baseMat, start, end, 6, currentRadius * 0.08F, currentRadius * 0.014F, blastRng,
                        0.55F, 0.92F, 1.00F, 0.92F * alpha, false, 0.0F, true);
            }
        }

        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, bufferSource, light);
    }

    /**
     * Draws a boiling, organically undulating additive plasma sphere using RenderType.lightning().
     */
    private static void drawBoilingPlasmaSphere(VertexConsumer vc, Matrix4f mat, float baseRadius,
                                                int latBands, int lonBands, float phase, float turbAmp,
                                                float r, float g, float b, float a) {
        for (int lat = 0; lat < latBands; lat++) {
            float theta0 = (float) (Math.PI * lat / latBands);
            float theta1 = (float) (Math.PI * (lat + 1) / latBands);
            float sinT0 = Mth.sin(theta0);
            float cosT0 = Mth.cos(theta0);
            float sinT1 = Mth.sin(theta1);
            float cosT1 = Mth.cos(theta1);

            for (int lon = 0; lon < lonBands; lon++) {
                float phi0 = (float) (2.0D * Math.PI * lon / lonBands);
                float phi1 = (float) (2.0D * Math.PI * (lon + 1) / lonBands);
                float sinP0 = Mth.sin(phi0);
                float cosP0 = Mth.cos(phi0);
                float sinP1 = Mth.sin(phi1);
                float cosP1 = Mth.cos(phi1);

                float r00 = displacedRadius(baseRadius, theta0, phi0, phase, turbAmp);
                float r10 = displacedRadius(baseRadius, theta1, phi0, phase, turbAmp);
                float r11 = displacedRadius(baseRadius, theta1, phi1, phase, turbAmp);
                float r01 = displacedRadius(baseRadius, theta0, phi1, phase, turbAmp);

                vc.vertex(mat, r00 * sinT0 * cosP0, r00 * cosT0, r00 * sinT0 * sinP0).color(r, g, b, a).endVertex();
                vc.vertex(mat, r10 * sinT1 * cosP0, r10 * cosT1, r10 * sinT1 * sinP0).color(r, g, b, a).endVertex();
                vc.vertex(mat, r11 * sinT1 * cosP1, r11 * cosT1, r11 * sinT1 * sinP1).color(r, g, b, a).endVertex();
                vc.vertex(mat, r01 * sinT0 * cosP1, r01 * cosT0, r01 * sinT0 * sinP1).color(r, g, b, a).endVertex();
            }
        }
    }

    private static float displacedRadius(float baseRadius, float theta, float phi, float phase, float turbAmp) {
        if (turbAmp <= 0.0001F) return baseRadius;
        float wave = Mth.sin(theta * 4.0F + phase * 2.0F) * Mth.cos(phi * 3.0F - phase * 1.6F)
                + 0.5F * Mth.sin(theta * 7.0F - phase * 2.5F + phi * 5.0F);
        return baseRadius * (1.0F + wave * turbAmp);
    }

    /**
     * Draws a wavy 3D plasma solar-flare ribbon looping around the boiling sphere.
     */
    private static void drawPlasmaFlareLoop(PoseStack poseStack, MultiBufferSource bufferSource,
                                            float radius, float halfWidth,
                                            float tiltX, float spinY, float tiltZ, float wavePhase,
                                            float r, float g, float b, float a) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(tiltX));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        poseStack.mulPose(Axis.YP.rotationDegrees(spinY));

        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();
        int segments = 36;

        for (int i = 0; i < segments; i++) {
            float a0 = (float) (2.0D * Math.PI * i / segments);
            float a1 = (float) (2.0D * Math.PI * (i + 1) / segments);

            // Sinusoidal prominence bulge along the loop
            float bulge0 = radius * (1.0F + 0.14F * Mth.sin(a0 * 3.0F + wavePhase));
            float bulge1 = radius * (1.0F + 0.14F * Mth.sin(a1 * 3.0F + wavePhase));
            float y0 = radius * 0.10F * Mth.cos(a0 * 2.0F - wavePhase * 1.3F);
            float y1 = radius * 0.10F * Mth.cos(a1 * 2.0F - wavePhase * 1.3F);

            float x0 = bulge0 * Mth.cos(a0), z0 = bulge0 * Mth.sin(a0);
            float x1 = bulge1 * Mth.cos(a1), z1 = bulge1 * Mth.sin(a1);

            // Outer colored flare band
            vc.vertex(mat, x0, y0 - halfWidth, z0).color(r, g, b, a).endVertex();
            vc.vertex(mat, x0, y0 + halfWidth, z0).color(r, g, b, a).endVertex();
            vc.vertex(mat, x1, y1 + halfWidth, z1).color(r, g, b, a).endVertex();
            vc.vertex(mat, x1, y1 - halfWidth, z1).color(r, g, b, a).endVertex();

            // Inner white-hot filament
            float coreW = halfWidth * 0.35F;
            vc.vertex(mat, x0, y0 - coreW, z0).color(1.0F, 1.0F, 1.0F, a).endVertex();
            vc.vertex(mat, x0, y0 + coreW, z0).color(1.0F, 1.0F, 1.0F, a).endVertex();
            vc.vertex(mat, x1, y1 + coreW, z1).color(1.0F, 1.0F, 1.0F, a).endVertex();
            vc.vertex(mat, x1, y1 - coreW, z1).color(1.0F, 1.0F, 1.0F, a).endVertex();
        }

        poseStack.popPose();
    }

    /**
     * Draws a smooth 48-segment circular magnetic-confinement plasma ring with a bright white core band.
     */
    private static void drawPlasmaRing(PoseStack poseStack, MultiBufferSource bufferSource,
                                       float ringRadius, float halfWidth,
                                       float tiltX, float spinY, float tiltZ,
                                       float r, float g, float b, float a) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(tiltX));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        poseStack.mulPose(Axis.YP.rotationDegrees(spinY));

        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();
        int segments = 48;

        drawRingBand(vc, mat, ringRadius, halfWidth, segments, r, g, b, a);
        drawRingBand(vc, mat, ringRadius, halfWidth * 0.35F, segments, 1.0F, 1.0F, 1.0F, Math.min(1.0F, a * 1.2F));

        poseStack.popPose();
    }

    private static void drawRingBand(VertexConsumer vc, Matrix4f mat, float radius, float halfW,
                                     int segments, float r, float g, float b, float a) {
        float innerR = Math.max(0.1F, radius - halfW);
        float outerR = radius + halfW;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (2.0D * Math.PI * i / segments);
            float a1 = (float) (2.0D * Math.PI * (i + 1) / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            vc.vertex(mat, innerR * c0, 0.0F, innerR * s0).color(r, g, b, a).endVertex();
            vc.vertex(mat, outerR * c0, 0.0F, outerR * s0).color(r, g, b, a).endVertex();
            vc.vertex(mat, outerR * c1, 0.0F, outerR * s1).color(r, g, b, a).endVertex();
            vc.vertex(mat, innerR * c1, 0.0F, innerR * s1).color(r, g, b, a).endVertex();

            vc.vertex(mat, radius * c0, -halfW, radius * s0).color(r, g, b, a * 0.8F).endVertex();
            vc.vertex(mat, radius * c0, halfW, radius * s0).color(r, g, b, a * 0.8F).endVertex();
            vc.vertex(mat, radius * c1, halfW, radius * s1).color(r, g, b, a * 0.8F).endVertex();
            vc.vertex(mat, radius * c1, -halfW, radius * s1).color(r, g, b, a * 0.8F).endVertex();
        }
    }

    /**
     * Draws a volumetric 3D jagged plasma lightning bolt with optional forked secondary branch.
     */
    private static void drawJaggedBolt(VertexConsumer vc, Matrix4f mat,
                                       Vector3f start, Vector3f end,
                                       int segments, float jitter, float thickness, Random rng,
                                       float r, float g, float b, float a,
                                       boolean hugSphere, float sphereRadius, boolean allowBranch) {
        Vector3f[] pts = new Vector3f[segments + 1];
        pts[0] = new Vector3f(start);
        pts[segments] = new Vector3f(end);

        for (int i = 1; i < segments; i++) {
            float t = (float) i / segments;
            Vector3f p = new Vector3f(
                    Mth.lerp(t, start.x, end.x),
                    Mth.lerp(t, start.y, end.y),
                    Mth.lerp(t, start.z, end.z)
            );
            if (hugSphere && p.lengthSquared() > 1.0E-4F) {
                p.normalize().mul(sphereRadius);
            }
            float amp = jitter * Mth.sin(t * (float) Math.PI);
            p.add(
                    (rng.nextFloat() * 2.0F - 1.0F) * amp,
                    (rng.nextFloat() * 2.0F - 1.0F) * amp,
                    (rng.nextFloat() * 2.0F - 1.0F) * amp
            );
            pts[i] = p;
        }

        for (int i = 0; i < segments; i++) {
            Vector3f p0 = pts[i];
            Vector3f p1 = pts[i + 1];
            Vector3f dir = new Vector3f(p1).sub(p0);
            if (dir.lengthSquared() < 1.0E-5F) continue;
            dir.normalize();

            Vector3f ref = Math.abs(dir.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            Vector3f side1 = new Vector3f(dir).cross(ref).normalize();
            Vector3f side2 = new Vector3f(dir).cross(side1).normalize();

            addBoltQuad(vc, mat, p0, p1, side1, thickness, r, g, b, a * 0.65F);
            addBoltQuad(vc, mat, p0, p1, side2, thickness, r, g, b, a * 0.65F);
            addBoltQuad(vc, mat, p0, p1, side1, thickness * 0.42F, 1.0F, 1.0F, 1.0F, a);
            addBoltQuad(vc, mat, p0, p1, side2, thickness * 0.42F, 1.0F, 1.0F, 1.0F, a);
        }

        // Optional forked secondary lightning branch from midpoint
        if (allowBranch && segments >= 4) {
            int midIdx = segments / 2;
            Vector3f branchStart = pts[midIdx];
            Vector3f mainDir = new Vector3f(end).sub(start);
            float mainLen = mainDir.length();
            if (mainLen > 0.1F) {
                Vector3f branchDir = new Vector3f(mainDir).normalize()
                        .add(randomUnitVector(rng).mul(0.85F)).normalize();
                Vector3f branchEnd = new Vector3f(branchStart).add(branchDir.mul(mainLen * 0.42F));
                drawJaggedBolt(vc, mat, branchStart, branchEnd, 3, jitter * 0.6F, thickness * 0.6F,
                        rng, r, g, b, a * 0.8F, false, 0.0F, false);
            }
        }
    }

    private static void addBoltQuad(VertexConsumer vc, Matrix4f mat,
                                    Vector3f p0, Vector3f p1, Vector3f side, float halfW,
                                    float r, float g, float b, float a) {
        float sx = side.x * halfW, sy = side.y * halfW, sz = side.z * halfW;
        vc.vertex(mat, p0.x - sx, p0.y - sy, p0.z - sz).color(r, g, b, a).endVertex();
        vc.vertex(mat, p0.x + sx, p0.y + sy, p0.z + sz).color(r, g, b, a).endVertex();
        vc.vertex(mat, p1.x + sx, p1.y + sy, p1.z + sz).color(r, g, b, a).endVertex();
        vc.vertex(mat, p1.x - sx, p1.y - sy, p1.z - sz).color(r, g, b, a).endVertex();
    }

    private static Vector3f randomUnitVector(Random rng) {
        double theta = rng.nextDouble() * Math.PI * 2.0D;
        double z = rng.nextDouble() * 2.0D - 1.0D;
        double r = Math.sqrt(Math.max(0.0D, 1.0D - z * z));
        return new Vector3f((float) (r * Math.cos(theta)), (float) z, (float) (r * Math.sin(theta)));
    }

    private static Vector3f randomSpherePoint(Random rng, float radius) {
        return randomUnitVector(rng).mul(radius);
    }

    private static Vector3f randomPerpendicular(Random rng, Vector3f v) {
        Vector3f axis = new Vector3f(v).cross(randomUnitVector(rng));
        if (axis.lengthSquared() < 1.0E-4F) {
            axis.set(0, 1, 0);
        }
        return axis.normalize();
    }

    private static Vector3f rotateAroundAxis(Vector3f v, Vector3f axis, float angleRad) {
        float cos = Mth.cos(angleRad);
        float sin = Mth.sin(angleRad);
        float dot = v.dot(axis);
        Vector3f cross = new Vector3f(axis).cross(v);
        return new Vector3f(
                v.x * cos + cross.x * sin + axis.x * dot * (1.0F - cos),
                v.y * cos + cross.y * sin + axis.y * dot * (1.0F - cos),
                v.z * cos + cross.z * sin + axis.z * dot * (1.0F - cos)
        );
    }

    @Override
    public ResourceLocation getTextureLocation(SuperPlasmaEntity entity) {
        return WHITE_TEX;
    }
}
