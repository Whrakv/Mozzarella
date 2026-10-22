package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mozzarella.entity.RcCarEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * “镜头”小车渲染器——非生物实体手动摆模型（参考 BoatRenderer）：
 * 沿用生物渲染的坐标翻转约定（scale(-1,-1,1) + 下移 1.501 + 180-yaw），模型面朝 -Z。
 */
public class RcCarRenderer extends EntityRenderer<RcCarEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/entity/rc_car.png");

    private final RcCarModel model;

    public RcCarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new RcCarModel(context.bakeLayer(RcCarModel.LAYER));
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(RcCarEntity entity, float entityYaw, float partialTicks,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // 遥控中第一人称：相机就在车里，不渲染车体（原版本会自动跳过相机实体，
        // 但 FirstPerson Model 之类的模组会强制渲染相机实体——遥控者会被自己的车壳糊脸）
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.getCameraEntity() == entity && mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - entityYaw));
        poseStack.scale(-1.0f, -1.0f, 1.0f);
        poseStack.translate(0.0f, -1.501f, 0.0f);

        float wheelRot = Mth.lerp(partialTicks, entity.wheelRotO, entity.wheelRot);
        model.setupAnim(entity, wheelRot, 0, 0, 0, 0);
        VertexConsumer vc = buffer.getBuffer(model.renderType(TEXTURE));
        model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RcCarEntity entity) {
        return TEXTURE;
    }
}
