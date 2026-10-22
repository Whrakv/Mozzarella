package com.mozzarella.client.mixin;

import com.mozzarella.client.FakerClientState;
import com.mozzarella.item.ModItems;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让【伪造枪】——以及开火后那 3 秒的持枪伪装——在别人眼里也是<b>举起来</b>的。
 *
 * <p>宿主抬手的判定（{@code BipedEntityModelMixin#isHoldingGun}）读的是
 * {@code entity.getMainHandItem()}，也就是<b>真实</b>手持物。而我们的伪装走的是
 * {@code AllowItemShowInHand} 事件，只换渲染用的 ItemStack、不动真实手持物——
 * 于是伪装期间别人看到的是一把<b>垂着的</b>左轮，一眼假。</p>
 *
 * <p>这里在 {@code setupAnim} 收尾时按同样的公式把主手抬起来，
 * 抬手参数照抄宿主 {@code holdGun}，保证和真枪的姿势一模一样。
 * 赋的是绝对角度，所以就算宿主已经抬过一次，再抬一次也是同一个结果。</p>
 */
@Mixin(HumanoidModel.class)
public abstract class FakerGunPoseMixin<T extends LivingEntity> {

    @Shadow
    public ModelPart rightArm;
    @Shadow
    public ModelPart leftArm;
    @Shadow
    public ModelPart head;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void mozzarella$holdFakeGunLikeRealOne(T entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        boolean holdingFakeGun = player.getMainHandItem().is(ModItems.FAKE_GUN);
        if (!holdingFakeGun && !FakerClientState.hasGunDisguise(player.getUUID())) {
            return;
        }
        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
        ModelPart arm = rightHanded ? this.rightArm : this.leftArm;
        arm.yRot = (rightHanded ? -0.3F : 0.3F) + this.head.yRot;
        arm.xRot = (float) (-Math.PI / 2) + this.head.xRot + 0.1F;
    }
}
