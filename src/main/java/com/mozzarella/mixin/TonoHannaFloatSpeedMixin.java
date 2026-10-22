package com.mozzarella.mixin;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.TonoHannaFloat;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【飘浮】的速度倍率（1.14.0.0-alpha.25 第 88 项）。
 *
 * <p>为什么不能像 alpha.22 那样改 {@code Abilities#setFlyingSpeed}：原版
 * {@code Player#getFlyingSpeed()} 只有在 <b>{@code abilities.flying == true}</b>（也就是创造飞行）
 * 时才读那个值，其余情况返回常量 <b>0.02</b>（疾跑 0.026）——而飘浮中的玩家不是"飞行状态"，
 * 所以他吃的是那个常量，改 abilities 一点用都没有（用户实测），
 * 也正因为这个 0.02，默认飘浮的实际速度约等于疾跑而不是创造飞行（第 86 项）。</p>
 *
 * <p>所以这里直接在返回值上按百分比缩放：{@code 原始值 × pct / 100}。
 * 判定"是不是飘浮中的汉娜"两侧都成立——服务端读 {@link TonoHannaFloat#isFloatingForSpeed}
 * 里的内存状态，客户端靠同步过来的 {@code noGravity} + 职业 id。</p>
 */
@Mixin(Player.class)
public class TonoHannaFloatSpeedMixin {

    @Inject(method = "getFlyingSpeed", at = @At("RETURN"), cancellable = true)
    private void mozzarella$scaleFloatSpeed(CallbackInfoReturnable<Float> cir) {
        Player self = (Player) (Object) this;
        if (!TonoHannaFloat.isFloatingForSpeed(self)) {
            return;
        }
        int pct = MozzarellaConfig.get().tonoHannaFloatSpeedPct;
        if (pct == 100) {
            return;
        }
        cir.setReturnValue(Math.max(0.002f, cir.getReturnValue() * pct / 100f));
    }
}
