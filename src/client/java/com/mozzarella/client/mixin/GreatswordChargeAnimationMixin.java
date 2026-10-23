package com.mozzarella.client.mixin;

import com.mozzarella.item.GreatswordItem;
import com.mozzarella.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 大剑蓄力用的是跟宿主刀一样的 {@code UseAnim.SPEAR}，但原版 ItemInHandRenderer.renderArmWithItem 的举枪姿势
 * 插值写死"除以 10 tick 就拉满"——刀自己蓄力只有 8 tick，插值和蓄力时长基本同步；大剑蓄力有 32 tick，
 * 10 tick 后剩下 22 tick 会全程僵在满值姿势。这里把这个除数在大剑手上时换成大剑自己的
 * {@link GreatswordItem#maxChargeTicks()}（走配置），让插值覆盖整个蓄力过程。
 *
 * <p>蓄力时模型固定 1.5× 放大（不再随蓄力进度渐进放大），其余物品不受影响。</p>
 */
@Mixin(ItemInHandRenderer.class)
public class GreatswordChargeAnimationMixin {

    @ModifyConstant(method = "renderArmWithItem", constant = @Constant(floatValue = 10.0f))
    private float mozzarella$slowGreatswordChargePose(float original, AbstractClientPlayer player, float partialTick,
            float attackAnim, InteractionHand hand, float equipProgress, ItemStack itemStack, float handHeight,
            PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        if (itemStack.getItem() instanceof GreatswordItem greatsword) {
            return greatsword.chargeTicksFor(player);
        }
        return original;
    }

    @Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", ordinal = 2))
    private void mozzarella$fixedGreatswordScale(PoseStack instance, float x, float y, float z,
            AbstractClientPlayer player, float partialTick, float attackAnim, InteractionHand hand,
            float equipProgress, ItemStack itemStack, float handHeight, PoseStack poseStack,
            MultiBufferSource bufferSource, int light) {
        if (itemStack.getItem() instanceof GreatswordItem) {
            instance.scale(1.5f, 1.5f, 1.5f);
            return;
        }
        instance.scale(x, y, z);
    }
}
