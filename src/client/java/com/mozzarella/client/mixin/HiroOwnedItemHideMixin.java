package com.mozzarella.client.mixin;

import com.mozzarella.item.ModItems;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2.4.1：希罗的私人物品（「希罗的手机」「希罗的钢笔」）<b>对其他人不可见</b>。
 *
 * <p>判据很直接：别人手上拿着这两样东西时，那一只手的物品渲染直接取消——他本人看得见自己手里
 * 有东西，其他人看过去是空的（与维蕾塔那种"整层都不画"不同，这里是<b>逐手</b>判的：
 * 另一只手上的刀/枪照常显示，不会平白给人送一个"看不见武器"的优势）。</p>
 *
 * <p>挂在 {@code ItemInHandLayer#renderArmWithItem}（逐只手画物品的那个方法）而不是
 * {@code render} 整层：签名已在 1.21.1 客户端类上核过（7 个参数，见工具 {@code javaps} 的输出）。</p>
 */
@Mixin(ItemInHandLayer.class)
public abstract class HiroOwnedItemHideMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void mozzarella$hideHiroPrivateItem(LivingEntity entity, ItemStack stack,
            ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, CallbackInfo ci) {
        if (!(entity instanceof Player other)) {
            return;
        }
        if (other == Minecraft.getInstance().player) {
            return; // 自己手里照常显示
        }
        if (stack.is(ModItems.HIRO_PHONE) || stack.is(ModItems.HIRO_PEN)) {
            ci.cancel();
        }
    }
}
