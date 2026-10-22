package com.mozzarella.client.mixin;

import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 遁影（爬行姿势）时别把犹大当成"在爬行"而削减移动输入。
 *
 * <p>{@code LocalPlayer#isMovingSlowly()} 的判据是 {@code isCrouching() || isVisuallyCrawling()}，
 * 而 {@code isVisuallyCrawling()} 正是"姿势为 SWIMMING 且不在水里"——我们为了把判定箱压到地面
 * 用的就是这个姿势，于是白白吃了一记<b>输入层</b>的减速。那是在移动输入上直接乘系数，
 * 速度 I 的属性加成根本抵不过它，实际表现就是遁影反而更慢。</p>
 *
 * <p>这里只摘掉爬行那一半：真正在潜行时仍然照常变慢。</p>
 */
@Mixin(LocalPlayer.class)
public class JudasCrawlSpeedMixin {

    @Inject(method = "isMovingSlowly", at = @At("HEAD"), cancellable = true)
    private void mozzarella$noShadowCrawlSlowdown(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (JudasShadowClientState.isInShadow(self.getUUID())) {
            cir.setReturnValue(self.isCrouching());
        }
    }
}
