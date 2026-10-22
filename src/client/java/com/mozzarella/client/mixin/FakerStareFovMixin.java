package com.mozzarella.client.mixin;

import com.mozzarella.client.FakerClientState;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 打了假玩家的人，在它消散前的那 1.5 秒里视野被拉近（投稿原文"视角放大"）。
 * 缩小 FOV 即望远镜式变焦，与"镜头"小车的变焦同一个注入点。
 */
@Mixin(GameRenderer.class)
public abstract class FakerStareFovMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void mozzarella$applyStareZoom(Camera camera, float partialTick, boolean useFovSetting,
            CallbackInfoReturnable<Double> cir) {
        // 两个职业共用这一处：伪造家的盯脸惩罚，与雾影显形时的强制转头。
        // 同时生效时取更狠的那个（正常不会撞上）。
        float zoom = Math.max(FakerClientState.stareZoom(),
                com.mozzarella.client.FogShadowClientState.stareZoom());
        if (zoom > 1.001f) {
            cir.setReturnValue(cir.getReturnValue() / zoom);
        }
    }
}
