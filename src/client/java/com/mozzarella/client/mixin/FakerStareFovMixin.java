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
 *
 * <p>2.4.5：原先这里取"伪造家盯脸"与"雾影显形强制转头"两者里更狠的一个；雾影删除后
 * 只剩伪造家这一支，取 max 的写法保留（将来再挂别的变焦来源直接并进来）。</p>
 */
@Mixin(GameRenderer.class)
public abstract class FakerStareFovMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void mozzarella$applyStareZoom(Camera camera, float partialTick, boolean useFovSetting,
            CallbackInfoReturnable<Double> cir) {
        float zoom = FakerClientState.stareZoom();
        if (zoom > 1.001f) {
            cir.setReturnValue(cir.getReturnValue() / zoom);
        }
    }
}
