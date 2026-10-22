package com.mozzarella.mixin;

import com.mozzarella.role.JudasShadow;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 遁影时保持平常的视线高度：判定箱照旧趴在地上（SWIMMING 姿势，Bug 168 修订：贴地判定箱
 * 必须保留），只有眼睛还站着。这里只改 {@link EntityDimensions} 的 eyeHeight，
 * 宽高（也就是真正的碰撞箱、别人要打的那块）原样不动。
 *
 * <p>注入点选 {@code Player#getDefaultDimensions} 而不是 {@code getDimensions}——后者在
 * {@code LivingEntity} 上是 final，且它只是在前者结果上再套缩放。</p>
 *
 * <p>两端都要拦：服务端读权威状态 {@link JudasShadow}，客户端读广播来的
 * {@link JudasShadowClientState}。</p>
 */
@Mixin(Player.class)
public class JudasEyeHeightMixin {

    @Inject(method = "getDefaultDimensions", at = @At("RETURN"), cancellable = true)
    private void mozzarella$keepStandingEye(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player self = (Player) (Object) this;
        boolean shadowed = self.level().isClientSide
                ? JudasShadowClientState.isInShadow(self.getUUID())
                : JudasShadow.isInShadow(self.getUUID());
        if (shadowed) {
            cir.setReturnValue(cir.getReturnValue()
                    .withEyeHeight(Player.STANDING_DIMENSIONS.eyeHeight()));
        }
    }
}