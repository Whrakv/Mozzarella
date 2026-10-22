package com.mozzarella.mixin;

import com.mozzarella.role.JudasShadow;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 遁影中的堕化犹大保持爬行姿势——<b>受击判定箱因此被 vanilla 压成 0.6 高贴地</b>，
 * 与旧版一致（Bug 168 修订：判定箱必须保持贴地原样，只把视线改回站立，见
 * JudasStandingEyeMixin）。
 *
 * <p>必须每 tick 顶住：vanilla 的 {@code Player#updatePlayerPose} 会按站立/潜行/游泳重新算一遍
 * 并覆盖我们设的姿势，而 1.21.1 的 Player 没有 Forge 那种 {@code setForcedPose}。</p>
 *
 * <p>两端都要拦：服务端读权威状态 {@link JudasShadow}，客户端读广播来的
 * {@link JudasShadowClientState}，否则客户端预测的碰撞箱会和服务端对不上。</p>
 */
@Mixin(Player.class)
public class JudasPoseMixin {

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void mozzarella$holdShadowPose(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        boolean shadowed = self.level().isClientSide
                ? JudasShadowClientState.isInShadow(self.getUUID())
                : JudasShadow.isInShadow(self.getUUID());
        if (shadowed) {
            self.setPose(Pose.SWIMMING);
            ci.cancel();
        }
    }
}
