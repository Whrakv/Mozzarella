package com.mozzarella.mixin;

import com.mozzarella.role.PigBoNeck;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 波奇【辘轳首·伸长】且"伸长时可使用道具"开着时，道具从<b>镜头所在的头尖</b>发出：
 * 把这名玩家的眼睛位置挪到头尖。两端共用——客户端的准星拾取与枪刀瞄准、服务端的交互距离校验都读它，
 * 所以必须两边一起改才对得上。何时覆盖、覆盖成哪里全在 {@link PigBoNeck#eyeOverride}。
 *
 * <p>两个重载都是 {@code final}（不能靠覆写），注入 HEAD 照样可行。这里每帧被所有实体调用很多次，
 * 判断的开销都压在 {@code eyeOverride} 开头几句里（非玩家 / 开关没开立刻返回）。</p>
 */
@Mixin(Entity.class)
public abstract class PigBoNeckEyeMixin {

    @Inject(method = "getEyePosition()Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true,
            require = 1)
    private void mozzarella$neckEye(CallbackInfoReturnable<Vec3> cir) {
        Vec3 tip = PigBoNeck.eyeOverride((Entity) (Object) this, 1.0f);
        if (tip != null) {
            cir.setReturnValue(tip);
        }
    }

    @Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true,
            require = 1)
    private void mozzarella$neckEyePartial(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        Vec3 tip = PigBoNeck.eyeOverride((Entity) (Object) this, partialTick);
        if (tip != null) {
            cir.setReturnValue(tip);
        }
    }
}
