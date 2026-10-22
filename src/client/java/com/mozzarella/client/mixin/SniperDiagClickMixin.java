package com.mozzarella.client.mixin;

import com.mozzarella.client.SniperDiag;

import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 狙击枪诊断的"点击那一刻"采样点：在左键按下的原始 GLFW 回调里，把手上拿着什么、
 * 槽位是几、狙击枪还剩多少冷却、膛里几发弹记下来（见 {@link SniperDiag}）。
 *
 * <p>宿主自己也在这个方法的 HEAD 上注入（它的第一句是"手上不是狙击枪就 return"），
 * 我们只是<b>读取</b>状态、不 cancel，所以谁先谁后都不影响结果。诊断关闭时整个回调
 * 第一句就返回，等于没有。</p>
 */
@Mixin(MouseHandler.class)
public class SniperDiagClickMixin {

    @Inject(method = "onPress(JIII)V", at = @At("HEAD"))
    private void mozzarella$diagSniperClick(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        if (!SniperDiag.enabled()) {
            return;
        }
        SniperDiag.onClick(net.minecraft.client.Minecraft.getInstance());
    }
}
