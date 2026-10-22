package com.mozzarella.client.mixin;

import com.mozzarella.client.RcCarClientControl;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 遥控“镜头”小车期间按焦距倍率缩小 FOV（望远镜式变焦）。Exposure 的截屏走当前渲染 FOV，
 * 所以拍出的照片自然就是变焦后的画面。
 */
@Mixin(GameRenderer.class)
public abstract class RcCarZoomFovMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void mozzarella$applyRemoteZoom(Camera camera, float partialTick, boolean useFovSetting,
            CallbackInfoReturnable<Double> cir) {
        if (RcCarClientControl.isRemoteControlling() && RcCarClientControl.getZoom() > 1.001f) {
            cir.setReturnValue(cir.getReturnValue() / RcCarClientControl.getZoom());
        }
    }
}
