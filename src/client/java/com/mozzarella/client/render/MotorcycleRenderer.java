package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.client.model.MotorcycleMesh;
import com.mozzarella.entity.MotorcycleEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * 外卖摩托渲染：网格数据来自 {@link MotorcycleMesh}（bbmodel 程序化生成），
 * 直接按 quad 顶点写进 {@code entityCutoutNoCull} 缓冲，不经过 ModelPart。
 */
public class MotorcycleRenderer extends EntityRenderer<MotorcycleEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "textures/entity/motorcycle.png");

    /** 复用向量：顶点变换与法线变换各一个，避免逐顶点分配（1.13.2.24，见 render）。 */
    private static final org.joml.Vector3f SCRATCH_POS = new org.joml.Vector3f();
    private static final org.joml.Vector3f SCRATCH_NORMAL = new org.joml.Vector3f();

    public MotorcycleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.7f;
    }

    @Override
    public ResourceLocation getTextureLocation(MotorcycleEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(MotorcycleEntity entity, float yaw, float tickDelta, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        poseStack.pushPose();
        // Bug 修复 134/136（子代理实测 MotorcycleMesh）：网格车头朝 +Z，且网格 xz 中心
        // 在 (0.9275, −0.9275) 不在实体原点——
        // ① 朝向：面朝 +Z 的网格不能用"面朝 −Z 模型"的 180−yaw（原实现车头朝运动反方向），
        //    改 −yaw（yaw0 恒等 ⇒ 车头 +Z = 前进方向）；
        // ② 对中：mulPose 之后再 translate（右乘 R·T，先对原始顶点减中心再转），
        //    平移量 = −网格中心 = (−0.9275, 0, +0.9275)，让车体几何中心与实体原点重合。
        // 附着点与拾取半径配套见 MotorcycleEntity（getPassengerAttachmentPoint / getPickRadius）。
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.translate(-0.9275f, 0.0f, 0.9275f);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // 1.13.2.24：原来逐顶点调 vc.addVertex(poseStack.last(), x, y, z) 与 setNormal(poseStack.last(), …)——
        // 这两条便利方法在 1.21.1 里各自 `new Vector3f()`，本网格 352 quad / 1401 顶点 = 约 2800 个
        // Vector3f/辆/帧。改成自己用复用向量做同一步变换（JOML 语义一致），法线每 quad 只算一次
        // （原来每个顶点都在重设同一个常量法线）。
        org.joml.Matrix4f poseMat = poseStack.last().pose();
        org.joml.Matrix3f normalMat = poseStack.last().normal();
        for (BakedQuad quad : MotorcycleMesh.QUADS) {
            org.joml.Vector3f norm = SCRATCH_NORMAL.set(0.0f, 1.0f, 0.0f).mul(normalMat);
            int[] vs = quad.getVertices();
            for (int i = 0; i < 4; i++) {
                int o = i * 8;
                float x = Float.intBitsToFloat(vs[o]);
                float y = Float.intBitsToFloat(vs[o + 1]);
                float z = Float.intBitsToFloat(vs[o + 2]);
                float u = Float.intBitsToFloat(vs[o + 4]);
                float v = Float.intBitsToFloat(vs[o + 5]);
                org.joml.Vector3f p = poseMat.transformPosition(x, y, z, SCRATCH_POS);
                vc.addVertex(p.x(), p.y(), p.z())
                        .setColor(-1)
                        .setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(norm.x(), norm.y(), norm.z());
            }
        }
        poseStack.popPose();
        super.render(entity, yaw, tickDelta, poseStack, buffer, light);
    }
}
