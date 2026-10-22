package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.ShadowBayonetHeldModel;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 手里握着的【暗仪刺刀】换成斜着那张贴图。
 *
 * <p>模型得在这里换而不是 {@code getModel} 里换：{@code getModel} 不知道这一帧是在画
 * 背包格子还是在画手上，而 {@code render} 的入参里正好摆着 {@link ItemDisplayContext}。
 * 换完再调一次自己，用一个开关防止无限递归。</p>
 */
@Mixin(ItemRenderer.class)
public abstract class ShadowBayonetHeldModelMixin {

    /** 重入开关。客户端渲染是单线程的，一个普通静态布尔就够。 */
    @Unique
    private static boolean mozzarella$swappingBayonet;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mozzarella$useSlantedBayonetInHand(ItemStack stack, ItemDisplayContext context, boolean leftHand,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay, BakedModel model,
            CallbackInfo ci) {
        if (mozzarella$swappingBayonet) {
            return;
        }
        BakedModel held = ShadowBayonetHeldModel.heldModelFor(stack, context);
        if (held == null || held == model) {
            return;
        }
        mozzarella$swappingBayonet = true;
        try {
            ((ItemRenderer) (Object) this)
                    .render(stack, context, leftHand, poseStack, buffer, light, overlay, held);
        } finally {
            mozzarella$swappingBayonet = false;
        }
        ci.cancel();
    }
}
