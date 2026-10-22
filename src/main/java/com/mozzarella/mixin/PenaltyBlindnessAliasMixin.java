package com.mozzarella.mixin;

import com.mozzarella.ModEffects;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 173（159 实现修正）：把「持枪惩罚」在读取层<b>别名</b>成原版失明/黑暗。
 *
 * <p>1.21.1 失明/黑暗观感全由 FogRenderer 雾系统以 {@code hasEffect/getEffect(BLINDNESS|DARKNESS)}
 * 驱动（MOB_EFFECT_FOG 只登记这两个 fog 函数）；上一版在 FogRenderer 的 TAIL 覆写雾参数不可靠
 * （渲染管线按帧缓存/重设，实测 173：失明/黑暗不生效）。这里直接让这两个查询在玩家带持枪惩罚
 * 时返回本效果实例——原版 fog 管线（雾收窄至约 5 格并变黑、末段还原）、{@code doesMobEffectBlockSky}
 * 遮天全部原样生效，且玩家身上仍然只有 {@code SOYOKOKODA_PENALTY}（服务端清除只 removeEffect
 * 它自己，159 语义不变）。</p>
 */
@Mixin(LivingEntity.class)
public class PenaltyBlindnessAliasMixin {

    private static boolean mozzarella$isBlindOrDark(Holder<MobEffect> holder) {
        return holder == MobEffects.BLINDNESS || holder == MobEffects.DARKNESS;
    }

    @Inject(method = "hasEffect(Lnet/minecraft/core/Holder;)Z", at = @At("HEAD"), cancellable = true)
    private void mozzarella$aliasPenalty(Holder<MobEffect> effect, CallbackInfoReturnable<Boolean> cir) {
        if (!mozzarella$isBlindOrDark(effect)) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.hasEffect(ModEffects.SOYOKOKODA_PENALTY)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$aliasPenaltyInstance(Holder<MobEffect> effect,
            CallbackInfoReturnable<MobEffectInstance> cir) {
        if (!mozzarella$isBlindOrDark(effect)) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        MobEffectInstance penalty = self.getEffect(ModEffects.SOYOKOKODA_PENALTY);
        if (penalty != null) {
            cir.setReturnValue(penalty);
        }
    }
}
