package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mozzarella.client.model.MozzarellaPlushModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 将 SRE 方块实体渲染器中的 CustomPlayerPlushModel.render() 重定向到
 * MozzarellaPlushModel.render()，使用正确的皮肤 UV 映射。
 */
@Mixin(targets = "org.agmas.noellesroles.client.renderer.SREPlushBlockEntityRenderer", remap = false)
public class PlushBerRedirectMixin {

    @Redirect(method = "renderCustomPlayerPlush",
            at = @At(value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/client/model/entity/CustomPlayerPlushModel;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"),
            remap = false, require = 1)
    private static void redirectBerRender(PoseStack poseStack, VertexConsumer buffer, int light, int overlay) {
        MozzarellaPlushModel.render(poseStack, buffer, light, overlay);
    }
}
