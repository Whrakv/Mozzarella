package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mozzarella.MozzarellaMod;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 【卫！】面具贴图的共享绘制工具：{@link WeiMaskFeatureRenderer}（活人脸）和
 * {@code PlayerBodyMaskMixin}（尸体骷髅头）都用它。面片绘制照搬宿主
 * {@code EmojiHelmetRenderer#renderOnFace}（贴在头部正前方、跟随头部旋转）。
 */
public final class WeiMaskRender {

    private static final ResourceLocation[] TEXTURES = new ResourceLocation[8];
    static {
        for (int i = 1; i <= 7; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(
                    MozzarellaMod.MOD_ID, "textures/modifier/wei/" + i + ".png");
        }
    }

    private WeiMaskRender() {
    }

    /** 取第 {@code index}（1~7）号表情贴图。 */
    public static ResourceLocation texture(int index) {
        return TEXTURES[Math.max(1, Math.min(7, index))];
    }

    /**
     * 在<b>当前头部模型空间</b>绘制一张面片（调用前应已 {@code head.translateAndRotate(poseStack)}）。
     */
    public static void renderOnFace(ResourceLocation texture, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        poseStack.pushPose();
        // z 向前推到 -0.30（原 -0.255 几乎贴在脸皮上会与模型 z-fighting/重叠）
        poseStack.translate(0.0F, -0.25F, -0.30F);

        float size = 0.32F;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(texture));

        consumer.addVertex(matrix, -size, -size, 0.0F).setColor(255, 255, 255, 255)
                .setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, -size, size, 0.0F).setColor(255, 255, 255, 255)
                .setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, size, size, 0.0F).setColor(255, 255, 255, 255)
                .setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, size, -size, 0.0F).setColor(255, 255, 255, 255)
                .setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);

        poseStack.popPose();
    }
}
