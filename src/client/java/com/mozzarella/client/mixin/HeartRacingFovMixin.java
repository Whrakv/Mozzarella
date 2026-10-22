package com.mozzarella.client.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 心跳加快的 FOV 脉冲——tick 级计时（非帧），与心跳声同频。效果刷新时重置起始 tick，与新的心跳声相位对齐。
 * 整合自 Koishi 附属模组，效果不变。
 */
@Mixin(AbstractClientPlayer.class)
public class HeartRacingFovMixin {

    private static final float AMPLITUDE  = 0.06f;
    private static final int   PERIOD     = 40;
    private static final int   BEAT_1_END = 2;
    private static final int   BEAT_2_END = 5;

    @Unique private int mozzarella$startTick = -1;
    @Unique private int mozzarella$prevDuration = -1;

    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void mozzarella$applyPulse(CallbackInfoReturnable<Float> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        MobEffectInstance inst = self.getEffect(com.mozzarella.ModEffects.HEART_RACING);
        if (inst == null) { mozzarella$startTick = -1; mozzarella$prevDuration = -1; return; }

        float original = cir.getReturnValue();

        // 首次出现或刷新 → 重置起始 tick
        if (mozzarella$startTick < 0) mozzarella$startTick = self.tickCount;
        if (mozzarella$prevDuration > 0 && inst.getDuration() > mozzarella$prevDuration + 5) {
            mozzarella$startTick = self.tickCount; // 对齐新的心跳声
        }
        mozzarella$prevDuration = inst.getDuration();

        int elapsed = self.tickCount - mozzarella$startTick;
        int phase = elapsed % PERIOD;

        float result = original;
        if (phase < BEAT_1_END) {
            float t = (float) phase / BEAT_1_END;
            result = original - AMPLITUDE * (float) Math.sin(Math.PI * 0.5 * t);
        } else if (phase < BEAT_2_END) {
            float t = (float) (phase - BEAT_1_END) / (BEAT_2_END - BEAT_1_END);
            result = original - AMPLITUDE * (float) Math.cos(Math.PI * 0.5 * t);
        }

        cir.setReturnValue(Mth.clamp(result, 0.5f, 2f));
    }
}
