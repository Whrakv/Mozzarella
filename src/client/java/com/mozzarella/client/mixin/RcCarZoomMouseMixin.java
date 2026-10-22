package com.mozzarella.client.mixin;

import com.mozzarella.client.RcCarClientControl;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 遥控“镜头”小车期间接管鼠标滚轮：调整焦距倍率（稀音投稿的"滚轮调整焦距"），
 * 并吞掉事件，防止滚轮同时切换本体的快捷栏格子。
 */
@Mixin(MouseHandler.class)
public abstract class RcCarZoomMouseMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void mozzarella$zoomWhileRemoteControlling(long windowPointer, double xOffset, double yOffset,
            CallbackInfo ci) {
        if (RcCarClientControl.isRemoteControlling()) {
            RcCarClientControl.adjustZoom(yOffset);
            ci.cancel();
        }
    }
}
