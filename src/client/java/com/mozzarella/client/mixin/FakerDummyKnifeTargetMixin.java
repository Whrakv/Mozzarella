package com.mozzarella.client.mixin;

import com.mozzarella.client.FakerDummyTargeting;
import com.mozzarella.client.RcCarTargeting;

import io.wifi.starrailexpress.content.item.KnifeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让刀也认得【假玩家】。忍者刀 / 潜行者刀 / 飞刀调的都是这一份，一并搞定。
 *
 * <p><b>这里是 1.9.1.1 之前"刀捅不动假人"的正主。</b>老写法是 {@code @Redirect}
 * 方法体里那句 {@code ProjectileUtil.getHitResultOnViewVector}，可宿主附属自己有一条
 * {@code PuppeteerBodyKnifeTargetMixin}，在 {@code getKnifeTarget} 的 <b>HEAD</b> 就
 * {@code setReturnValue} 走人了——方法体压根执行不到，我们的 Redirect 是死代码，
 * 而且<b>没有任何报错</b>。</p>
 *
 * <p>所以改成在 {@code RETURN} 上接管返回值，并把 {@code priority} 提到 1500：
 * Mixin 按优先级<b>升序</b>应用，我们排在宿主那条（默认 1000）后面，
 * 它 HEAD 注入时插进去的那条 return 也在我们的 {@code @At("RETURN")} 扫描范围内，
 * 于是无论它怎么改，最后一句话都是我们说的。</p>
 */
@Mixin(value = KnifeItem.class, remap = false, priority = 1500)
public class FakerDummyKnifeTargetMixin {

    @Inject(method = "getKnifeTarget", at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void mozzarella$adjustTarget(Player user, CallbackInfoReturnable<HitResult> cir) {
        // 第 169 项：最后再过一道"摄影车"——刀也要砍得中小车
        // 波奇【辘轳首·伸长】：刀尖先碰到伸出去的头 → 判成捅中他本人
        cir.setReturnValue(RcCarTargeting.adjust(user, com.mozzarella.client.PigBoNeckClient.adjustTarget(user,
                FakerDummyTargeting.adjust(user, cir.getReturnValue(), true))));
    }
}
