package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.BroomHeldPose;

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
 * 2.5.3.2：把【扫帚】第三人称的握持姿态换成配置里的值（见 {@link BroomHeldPose}）。
 *
 * <p>拦 {@code ItemRenderer#render}：所有物品最终都从这里画出来，入参自带
 * {@link ItemDisplayContext}，正好能只接管"第三人称左右手"这一档；第一人称、
 * 物品栏、掉落物都不受影响。</p>
 *
 * <p>叠完姿态再调一次自己，用静态开关防止无限递归（客户端渲染单线程，一个布尔足够，
 * 与 {@code ShadowBayonetHeldModelMixin} 同一写法）。</p>
 */
@Mixin(ItemRenderer.class)
public abstract class BroomPoseMixin {

    @Unique
    private static boolean mozzarella$posingBroom;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mozzarella$applyBroomHeldPose(ItemStack stack, ItemDisplayContext context, boolean leftHand,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay, BakedModel model,
            CallbackInfo ci) {
        if (mozzarella$posingBroom) {
            return;
        }
        if (!BroomHeldPose.isBroom(stack) || !BroomHeldPose.isThirdPerson(context)) {
            return;
        }
        mozzarella$posingBroom = true;
        poseStack.pushPose();
        try {
            BroomHeldPose.apply(poseStack, context);
            ((ItemRenderer) (Object) this)
                    .render(stack, context, leftHand, poseStack, buffer, light, overlay, model);
        } finally {
            poseStack.popPose();
            mozzarella$posingBroom = false;
        }
        ci.cancel();
    }
}
