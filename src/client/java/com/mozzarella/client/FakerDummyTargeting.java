package com.mozzarella.client;

import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.network.FakerDummyHitPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 修正宿主各把武器算出来的<b>命中目标</b>。两件事：
 *
 * <ol>
 *   <li><b>加上【假玩家】</b>——宿主每把武器的筛选器都写死了 {@code instanceof Player}，
 *       假人是 Mob，站在面前也是穿过去；</li>
 *   <li><b>剔掉隐匿中的雾影</b>（裁定 2：连打都打不到）。</li>
 * </ol>
 *
 * <p><b>为什么不再去改筛选器</b>（1.9.1.2 前的做法是 {@code @Redirect} 那句
 * {@code ProjectileUtil.getHitResultOnViewVector} 再往筛选器上套一层 or）：
 * 宿主附属自己有一条 {@code PuppeteerBodyKnifeTargetMixin}，在 {@code KnifeItem#getKnifeTarget}
 * 的 <b>HEAD</b> 就 {@code setReturnValue} 走人了——方法体里的 Redirect 根本执行不到，
 * <b>刀因此永远打不中假人</b>。改成在<b>返回值</b>上做手脚（配合 {@code priority = 1500}
 * 让我们最后应用），谁在前面怎么改都盖不住。</p>
 *
 * <p><b>射程不用传</b>：宿主打空时返回的是"射线终点"那个 MISS，打中墙时返回墙面，
 * 所以"原始结果到眼睛的距离"天然就是这把武器这一枪的有效射程，直接拿来找假人即可。
 * 顺带白捡了遮挡判定——墙后面的假人不会被打到。</p>
 */
public final class FakerDummyTargeting {

    private FakerDummyTargeting() {
    }

    /**
     * @param report 命中假人后是否顺手向服务端补一条我方的命中包。宿主每把武器发的包都不一样
     *               （刀 {@code KnifeStabPayload}、多数枪 {@code GunShootPayload}、狙
     *               {@code SniperShootPayload}、消防斧 {@code FireAxeStabPayload}，
     *               最后那个的接收端还是个 lambda，压根钩不上），与其一个个去钩，不如统一自己报一条。
     */
    public static HitResult adjust(Player user, HitResult original, boolean report) {
        if (user == null || original == null || !user.level().isClientSide()) {
            return original;
        }

        // 隐匿中的雾影：判成打空。让子弹继续飞到他身后的人当然更讲究，但那要重建这把武器的
        // 筛选器（每把都不一样），而"雾影挡了一枪"本来也只在他正好站在射线上时才会发生。
        if (original instanceof EntityHitResult hit && FogShadowClientState.isHiddenFromLocal(hit.getEntity())) {
            Vec3 loc = original.getLocation();
            original = BlockHitResult.miss(loc, Direction.UP, BlockPos.containing(loc));
        }

        double range = original.getLocation().distanceTo(user.getEyePosition());
        if (range <= 0.0) {
            return original;
        }
        HitResult dummyHit = ProjectileUtil.getHitResultOnViewVector(user,
                entity -> entity instanceof FakerDummyEntity, range);
        if (!(dummyHit instanceof EntityHitResult hit)) {
            return original;
        }

        Entity dummy = hit.getEntity();
        if (report) {
            ClientPlayNetworking.send(new FakerDummyHitPayload(dummy.getId()));
        }
        return hit;
    }
}
