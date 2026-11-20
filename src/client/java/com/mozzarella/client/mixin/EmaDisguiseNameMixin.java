package com.mozzarella.client.mixin;

import com.mozzarella.client.ema.EmaClientState;
import com.mozzarella.role.SakurabaEmaRole;

import io.wifi.starrailexpress.api.SREAbstractInfoClass;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【被动·自认平凡】的"职业名"部分。
 *
 * <p>注意：{@code getDisplayName} / {@code getDisplayNameWithColor} 是声明在
 * <b>{@link SREAbstractInfoClass}</b> 上的（{@code SRERole} 没覆写），所以必须挂父类，
 * 挂在 {@code SRERole} 上注入不到（mixin 只能注入目标类自己声明的方法）。</p>
 */
@Mixin(value = SREAbstractInfoClass.class, remap = false)
public class EmaDisguiseNameMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void mozzarella$disguiseDisplayName(CallbackInfoReturnable<Component> cir) {
        if (hidden()) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    @Inject(method = "getDisplayNameWithColor", at = @At("RETURN"), cancellable = true)
    private void mozzarella$disguiseDisplayNameWithColor(CallbackInfoReturnable<Component> cir) {
        if (hidden()) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    private boolean hidden() {
        if (!((Object) this instanceof SRERole self) || !SakurabaEmaRole.isEma(self)) {
            return false;
        }
        if (EmaClientState.active()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && SakurabaEmaRole.isEma(mc.player);
    }
}
