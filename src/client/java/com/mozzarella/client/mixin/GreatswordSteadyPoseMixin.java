package com.mozzarella.client.mixin;

import com.mozzarella.item.ModItems;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 稳住大剑蓄力时的第三人称举刀姿势——修掉"别人看着会大幅上下抖"。
 *
 * <p>原版 {@code HumanoidModel} 对 {@code ArmPose.THROW_SPEAR} 的处理是
 * {@code rightArm.xRot = rightArm.xRot * 0.5F - PI}，<b>保留了一半的走路摆臂分量</b>。
 * 拿三叉戟时看不太出来，但大剑第三人称的 scale 是 1.28（原版剑只有 0.85），
 * 这半份摆动被同比放大，走动时就成了明显的上下大幅晃动。</p>
 *
 * <p>这里在 {@code setupAnim} 之后把举刀那只手臂的角度钉死，去掉摆动分量，
 * 只在<b>手持大剑且正在蓄力</b>时生效，不影响任何其它物品与姿势。</p>
 */
@Mixin(HumanoidModel.class)
public class GreatswordSteadyPoseMixin {

    /** 举刀定角：与原版 THROW_SPEAR 的基准一致（手臂向后上方举起）。 */
    private static final float STEADY_X_ROT = (float) -Math.PI;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void mozzarella$steadyGreatswordPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !player.isUsingItem()) {
            return;
        }
        if (!(player.getUseItem().getItem() instanceof com.mozzarella.item.GreatswordItem)) {
            return;
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        ModelPart arm = usingArmIsRight(player) ? model.rightArm : model.leftArm;
        arm.xRot = STEADY_X_ROT;
        arm.yRot = 0.0F;
        arm.zRot = 0.0F;
    }

    /** 正在使用的那只手是否是模型的右臂（要同时考虑主手/副手与左右利手）。 */
    private static boolean usingArmIsRight(Player player) {
        HumanoidArm main = player.getMainArm();
        HumanoidArm using = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? main
                : main.getOpposite();
        return using == HumanoidArm.RIGHT;
    }
}
