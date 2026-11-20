package com.mozzarella.client.mixin;

import com.mozzarella.client.ema.EmaClientState;
import com.mozzarella.role.SakurabaEmaRole;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【被动·自认平凡】的收尾：觉醒前不让她打开职业图鉴（图鉴里会显示她的职业 id，
 * 名字能换、「mozzarella:sakuraba_ema」换不掉，等于白藏）。
 */
@Mixin(value = Minecraft.class, remap = false)
public class EmaIntroGuardMixin {

    private static final String INTRO_SCREEN = "org.agmas.noellesroles.client.screen.RoleIntroduceScreen";

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void mozzarella$guardIntro(Screen screen, CallbackInfo ci) {
        if (screen == null || !INTRO_SCREEN.equals(screen.getClass().getName())) {
            return;
        }
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.player == null || EmaClientState.active()) {
            return;
        }
        if (!SakurabaEmaRole.isEma(mc.player)) {
            return;
        }
        mc.player.displayClientMessage(Component.translatable("message.mozzarella.ema.intro_blocked"), true);
        ci.cancel();
    }
}
