package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.render.WeiMaskRender;
import com.mozzarella.modifier.ModModifiers;

import io.wifi.starrailexpress.client.render.entity.PlayerBodyEntityRenderer;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【卫！】死亡面具：给持有 {@link ModModifiers#WEI} 的玩家尸体的<b>骷髅头</b>贴上 7 号表情。
 *
 * <p>宿主 {@code PlayerBodyEntityRenderer} 完全重写了 {@code render()} 且不调用特性渲染层，故活人用的
 * {@code WeiMaskFeatureRenderer} 对尸体无效。这里注入其内部渲染方法、在<b>骷髅 pass</b>（scale=0.95，
 * 不随皮肤本体下沉，留在地面）绘制完模型后把面具画到 {@code head} 上——面具"挂在骨头上、不下沉"。</p>
 */
@Mixin(PlayerBodyEntityRenderer.class)
public class PlayerBodyMaskMixin {

    @Inject(
            method = "render(Lio/wifi/starrailexpress/content/entity/PlayerBodyEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/client/renderer/RenderType;FF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/HumanoidModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
                    shift = At.Shift.AFTER))
    private void mozzarella$corpseMask(PlayerBodyEntity entity, float f, float g, PoseStack matrixStack,
            MultiBufferSource provider, int light, HumanoidModel<PlayerBodyEntity> model,
            RenderType renderLayer, float scale, float alpha, CallbackInfo ci) {
        // 只在骷髅 pass 上画（皮肤本体 scale=1 会下沉；骷髅 scale=0.95 留在地面）
        if (scale >= 1.0F) {
            return;
        }
        if (!WorldModifierComponent.KEY.get(entity.level()).isModifier(entity.getPlayerUuid(), ModModifiers.WEI)) {
            return;
        }
        matrixStack.pushPose();
        model.head.translateAndRotate(matrixStack);
        // 骷髅头朝向与活人玩家模型相反，绕 Y 轴转 180° 把面具从后脑勺挪到正脸
        matrixStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        WeiMaskRender.renderOnFace(WeiMaskRender.texture(7), matrixStack, provider);
        matrixStack.popPose();
    }
}
