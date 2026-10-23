package com.mozzarella.client.mixin;

import com.mozzarella.client.BadSoyokokodaTargeting;
import com.mozzarella.client.FakerDummyTargeting;
import com.mozzarella.client.RcCarTargeting;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让<b>每一把枪</b>都打得中【假玩家】，并且都打不中隐匿中的雾影。
 *
 * <p>宿主没有"枪"这个统一基类：左轮、标准左轮、狙击枪、警长左轮、巡逻队左轮、马匪左轮、
 * 一次性左轮、015、处刑枪各写各的 {@code getGunTarget(Player)}，筛选器也各不相同
 * （有的还额外认傀儡本体、鸽子、彩虹马……）。好在签名完全一致，一条多目标 mixin 就能全包。
 * 1.9.1.1 之前只钩了左轮与标准左轮两把，所以<b>只有普通左轮能打中假人</b>。</p>
 *
 * <p>德林杰不在名单里是故意的：它的 {@code getGunTarget} 直接转调 {@code RevolverItem} 那份，
 * 再钩一次就成了套两层。</p>
 *
 * <p>改返回值而不是改筛选器的理由、以及为什么不用传射程，见
 * {@link FakerDummyTargeting}。</p>
 *
 * <p><b>凑so 的穿墙弹也挂在这里</b>，而不是另开一条 mixin。1.10.0.0~1.11.1.1 曾经
 * 单开过一条 {@code BadSoyokokodaPierceTargetMixin}（priority 1600，本想"最后说了算"），
 * <b>结果那条从来没执行过</b>：可取消的 {@code @Inject} 在回调之后会插一句
 * "{@code if (cir.isCancelled()) return cir.getReturnValue();}"，而本类这条回调
 * <b>无条件 {@code setReturnValue}</b>（setReturnValue 本身就等于 cancel），
 * 又因为优先级低（1500 先应用 = 先执行）排在前面——后面那条穿墙回调直接被短路。
 * 症状就是"枪能打死人，就是穿不了墙"。<b>同一个注入点上想接力，只能写成一条链</b>：
 * 先算穿墙（无视地形的实体射线），再把结果交给假人/雾影那套修正。</p>
 */
@Mixin(value = {
        io.wifi.starrailexpress.content.item.RevolverItem.class,
        io.wifi.starrailexpress.content.item.StandardRevolverItem.class,
        io.wifi.starrailexpress.content.item.SniperRifleItem.class,
        org.agmas.noellesroles.content.item.SheriffRevolverItem.class,
        org.agmas.noellesroles.content.item.PatrollerRevolverItem.class,
        org.agmas.noellesroles.content.item.BanditRevolverItem.class,
        org.agmas.noellesroles.content.item.OnceRevolverItem.class,
        org.agmas.noellesroles.content.item.ZeroOneFiveGunItem.class,
        org.agmas.noellesroles.game.roles.innocence.fool.ExecutionerGunItem.class
}, remap = false, priority = 1500)
public class FakerDummyGunTargetMixin {

    @Inject(method = "getGunTarget", at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void mozzarella$adjustTarget(Player user, CallbackInfoReturnable<HitResult> cir) {
        // 顺序有讲究：穿墙先跑，拿到"无视地形"的那个目标之后，再让假人 / 隐匿雾影去修正它。
        // 反过来的话，假人是按原始结果的距离去找的，穿墙那一枪的射程就传不进去。
        // 非狙击枪、非穿墙弹、非凑so 时 adjust 原样返回，等于不存在。
        HitResult pierced = BadSoyokokodaTargeting.adjust(user, cir.getReturnValue());
        // 第 169 项：最后再过一道"摄影车"——宿主每把枪的筛选器同样不认小车（跟假人一个病根）
        // 波奇【辘轳首·伸长】：射线先擦到伸出去的头 → 判成打中他本人。排在假人之后（假人挡在前面时射程已被截短）
        cir.setReturnValue(RcCarTargeting.adjust(user, com.mozzarella.client.PigBoNeckClient.adjustTarget(user,
                FakerDummyTargeting.adjust(user, pierced, true))));
    }
}
