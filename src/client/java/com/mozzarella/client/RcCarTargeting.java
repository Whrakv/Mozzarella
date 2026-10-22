package com.mozzarella.client;

import com.mozzarella.entity.RcCarEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 第 169 项（用户 9/30）：让**每一把枪**都打得中【摄影车】。
 *
 * <p>宿主各把武器的目标筛选器都写死了 {@code instanceof Player}（跟【假玩家】同一条病根，
 * 见 {@link FakerDummyTargeting}），所以拿着枪对着小车开枪等于打空气。这里按同样的办法在
 * <b>返回值</b>上做手脚：拿"原始命中点到眼睛的距离"当这一枪的射程，在射线上再找一次小车，
 * 命中了就改投给它——墙后 / 更远的车自然不会被打到（遮挡判定是白捡的）。</p>
 *
 * <p>服务端那一步在 {@code RcCarGunHitMixin}：宿主收到"打的是小车"的包之后不认得它，
 * 会照常走完"枪响 + 枪口火焰"，而我们就趁那一刻把车拆掉。</p>
 */
public final class RcCarTargeting {

    private RcCarTargeting() {
    }

    /** 在宿主算出来的命中结果上修正：射线上有更近的小车就改投小车。 */
    public static HitResult adjust(Player user, HitResult original) {
        if (user == null || original == null || !user.level().isClientSide()) {
            return original;
        }
        double range = original.getLocation().distanceTo(user.getEyePosition());
        if (range <= 0.0) {
            return original;
        }
        HitResult carHit = ProjectileUtil.getHitResultOnViewVector(user,
                entity -> entity instanceof RcCarEntity car && !car.isRiddenBy(user), range);
        if (!(carHit instanceof EntityHitResult hit)) {
            return original;
        }
        // 已经有别的命中结果时取**更近**的那个：车挡在人前面才算车挨了这一下
        double carDistance = hit.getLocation().distanceTo(user.getEyePosition());
        if (original instanceof EntityHitResult current
                && current.getLocation().distanceTo(user.getEyePosition()) <= carDistance) {
            return original;
        }
        return hit;
    }

    /** 这个实体是不是摄影车（服务端那边也用它判命中）。 */
    public static boolean isCar(Entity entity) {
        return entity instanceof RcCarEntity;
    }
}
