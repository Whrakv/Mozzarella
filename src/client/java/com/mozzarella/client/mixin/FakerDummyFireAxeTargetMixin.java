package com.mozzarella.client.mixin;

import com.mozzarella.client.FakerDummyTargeting;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 消防斧也是杀人的家伙（雾影那张补偿表里就有它），同样得能砍到【假玩家】。
 *
 * <p>它的攻击包 {@code FireAxeStabPayload} 在服务端是由 {@code ModPacketsReciever} 里一个
 * <b>匿名 lambda</b> 接的，方法名由编译器生成、随改动漂移，钩不得；所以这一路完全靠
 * {@link FakerDummyTargeting} 自己补发的那条命中包。</p>
 */
@Mixin(value = org.agmas.noellesroles.content.item.FireAxeItem.class, remap = false, priority = 1500)
public class FakerDummyFireAxeTargetMixin {

    @Inject(method = "getFireAxeTarget", at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void mozzarella$adjustTarget(Player user, CallbackInfoReturnable<HitResult> cir) {
        cir.setReturnValue(FakerDummyTargeting.adjust(user, cir.getReturnValue(), true));
    }
}
