package com.mozzarella.client.mixin;

import com.mozzarella.client.FogShadow2ClientState;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【雾影残像】只有雾影一伙看得见。
 *
 * <p>做法与旧雾影那条（{@link FogShadowInvisibleMixin}）同源，但<b>不给残像挂原版隐身效果</b>——
 * 残像要能正常走路、正常被推、正常挡门，只是别人渲染不出来而已，挂上原版隐身反而会连带
 * 碰撞规则一起变。所以这里直接改写 {@code isInvisible} 的返回值，一处判定管完。</p>
 *
 * <p>雾影正在显形的那几秒，残像一并现身——那一下他们是一起吓人的，
 * 判定在 {@code FogShadow2ClientState.isHiddenFrom} 里。</p>
 *
 * <p>两条 {@code @Inject} 挂同一个 {@code isInvisible} 是安全的：各自只在
 * "目标确实是自己这一方的人"时才 {@code setReturnValue}，互不相干（会打架的是 {@code @Redirect}）。</p>
 *
 * <p>{@code level().isClientSide()} 那道闸不能省：单机里客户端与服务端共用同一份类。</p>
 */
@Mixin(Entity.class)
public class FogShadow2AfterimageInvisibleMixin {

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    private void mozzarella$afterimageInvisible(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide()) {
            return;
        }
        if (FogShadow2ClientState.isHiddenFromLocal(self)) {
            cir.setReturnValue(true);
        }
    }
}
