package com.mozzarella.mixin;

import com.mozzarella.role.JudasMarkDebuff;
import com.mozzarella.role.JudasShadow;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.4.0：被噬影者的<b>体力上限</b>削减（1 层 −20%、2 层 −40%）。
 *
 * <p><b>为什么挂在宿主这个方法上</b>：客户端体力条的上限就是
 * {@code StaminaProvider#getMaxStamina} →{@code SRERole#getMaxSprintTime(Player)} ×
 * {@code ModEffects#getStaminaCapacityMultiplier(LivingEntity)}（用类文件签名核过：静态、收
 * {@code LivingEntity}、返回 {@code float}）。改这一个乘数，服务端的疾跑判定与客户端的 HUD
 * 同时变小，不需要自己另开一条"体力上限"通道。</p>
 *
 * <p><b>两端取值</b>：服务端读权威表 {@link JudasShadow#markCount}，客户端读广播来的
 * {@link JudasShadowClientState#marksOn}（同一套双端范式见 {@code JudasEyeHeightMixin}）。</p>
 *
 * <p><b>签名风险</b>：目标方法在宿主里是静态的，所以回调也必须静态；参数类型逐字为
 * {@code LivingEntity}（class_1309）。改宿主大版本后必须跑 {@code tools\mixin_inject_audit.py}。</p>
 */
@Mixin(value = ModEffects.class, remap = false)
public class JudasStaminaCapMixin {

    @Inject(method = "getStaminaCapacityMultiplier", at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$shrinkStaminaCap(LivingEntity entity, CallbackInfoReturnable<Float> cir) {
        if (!(entity instanceof Player player)) {
            return;
        }
        int marks = player.level().isClientSide
                ? JudasShadowClientState.marksOn(player.getUUID())
                : JudasShadow.markCount(player.getUUID());
        float factor = JudasMarkDebuff.capacityFactor(marks);
        if (factor < 1.0F) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }
}
