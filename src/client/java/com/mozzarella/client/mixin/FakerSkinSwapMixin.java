package com.mozzarella.client.mixin;

import com.mozzarella.client.FakerClientState;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【欺诈】之后的 15 秒里，伪造家在所有人眼中顶着假玩家那张皮。
 *
 * <p>直接改 {@code getSkin()} 而不是只改贴图路径：这个返回值里还带着模型类型（宽臂 / 细臂），
 * 只换贴图会出现细臂皮肤套在宽臂模型上的错位。</p>
 */
@Mixin(AbstractClientPlayer.class)
public abstract class FakerSkinSwapMixin {

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void mozzarella$applyFakerSkinSwap(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        PlayerSkin swapped = FakerClientState.swappedSkin(self.getUUID());
        if (swapped != null) {
            cir.setReturnValue(swapped);
        }
    }
}
