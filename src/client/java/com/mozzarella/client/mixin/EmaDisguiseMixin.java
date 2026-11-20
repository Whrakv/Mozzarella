package com.mozzarella.client.mixin;

import com.mozzarella.client.ema.EmaClientState;
import com.mozzarella.role.SakurabaEmaRole;

import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【被动·自认平凡】：开局前 {@code emaRevealSeconds} 秒，<b>樱羽艾玛自己</b>看到的一切职业信息
 * 都是「平民」——职业名、简介、详细介绍、目标四处一起换。
 *
 * <p>只作用于本地玩家的客户端，且只在"自己就是艾玛、且还没觉醒"时替换；对别人来说她的职业
 * 本来就不显示，所以不存在"骗不到别人"的问题。</p>
 */
@Mixin(value = SRERole.class, remap = false)
public class EmaDisguiseMixin {

    @Inject(method = "getDescription", at = @At("RETURN"), cancellable = true)
    private void mozzarella$disguiseDescription(CallbackInfoReturnable<Component> cir) {
        if (hidden()) {
            cir.setReturnValue(Component.translatable("info.screen.roleid.civilian"));
        }
    }

    @Inject(method = "getSimpleDescription", at = @At("RETURN"), cancellable = true)
    private void mozzarella$disguiseSimpleDescription(CallbackInfoReturnable<Component> cir) {
        if (hidden()) {
            cir.setReturnValue(Component.translatable("info.screen.roleid.civilian.simple"));
        }
    }

    @Inject(method = "getGoal", at = @At("RETURN"), cancellable = true)
    private void mozzarella$disguiseGoal(CallbackInfoReturnable<Component> cir) {
        if (hidden()) {
            cir.setReturnValue(Component.translatable("announcement.star.goals.civilian"));
        }
    }

    /** 当前这个职业对象是不是"还没觉醒的艾玛"、且本地玩家就是她。 */
    private boolean hidden() {
        SRERole self = (SRERole) (Object) this;
        if (!SakurabaEmaRole.isEma(self)) {
            return false;
        }
        if (EmaClientState.active()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && SakurabaEmaRole.isEma(mc.player);
    }
}
