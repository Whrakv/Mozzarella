package com.mozzarella.client.mixin;

import com.mozzarella.item.ModItems;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 71：技能键遁影时自动举刀。
 *
 * <p>右键蓄力模式走 {@code startUsingItem}，原版 {@code getArmPose} 见到"使用中 + SPEAR 动画"
 * 自己就会给 {@code ArmPose.THROW_SPEAR}（举刀待捅）。技能键开关模式没有蓄力，{@code isUsingItem}
 * 恒为 false，于是手一直垂着——遁影里明明握着刀，看着却像空手。这里在遁影中且该手握着刺刀时
 * 直接返回举刀姿势（第一人称的持物手臂与第三人称的模型姿势都读这个方法）。</p>
 */
@Mixin(PlayerRenderer.class)
public abstract class ShadowBayonetArmPoseMixin {

    @Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$raiseBayonetInShadow(AbstractClientPlayer player, InteractionHand hand,
            CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        if (!JudasShadowClientState.isInShadow(player.getUUID())) {
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(ModItems.SHADOW_BAYONET)) {
            return;
        }
        cir.setReturnValue(HumanoidModel.ArmPose.THROW_SPEAR);
    }
}
