package com.mozzarella.client;

import com.mozzarella.item.SniperAmmo;
import com.mozzarella.role.BadSoyokokodaRole;

import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 【穿墙马格南】的射线：完全无视地形，只找人。
 *
 * <p>宿主的狙击枪射线走的是 {@code SniperProjectileUtil.getSniperHitResult}，那份会被方块挡住
 * （只对屏障与屏障镶板网开一面）。穿墙弹要的是"只要杀手直觉看得见就打得到"，
 * 所以直接换成一条<b>只做实体检测</b>的射线：{@code ProjectileUtil.getEntityHitResult}
 * 压根不看方块。</p>
 *
 * <p><b>只有穿墙弹走这条替换</b>（{@link #adjust} 里那个 {@code != PIERCING} 就是全部条件）：
 * 普通 / 消音 / 贯穿 / 亡命 / <b>爆破</b>（第 271 项）都原样用宿主那份会被墙挡住的射线——
 * 爆破弹正是靠宿主射线返回的 {@code BlockHitResult} 才拿到"命中墙体"这件事
 * （客户端把它塞进 {@code SniperShootPayload.hitBlockPos}），所以它<b>不能</b>走到这条分支里来。</p>
 *
 * <p>判定跑在客户端——狙击枪本来就是<b>客户端算射线、服务端照收</b>的（见
 * {@code SniperRifleItem.tryShootFromKeybind} → {@code SniperShootPayload}），
 * 宿主自己也不做视线复核。装的是哪一种弹药记在枪的 ItemStack 组件上，客户端读得到
 * （见 {@link SniperAmmo}）。</p>
 *
 * <p>调用点在 {@code FakerDummyGunTargetMixin}——那条 mixin 是所有枪械
 * {@code getGunTarget} 的<b>唯一</b>返回值钩子。别再为穿墙单开一条：
 * 同一个注入点上先 {@code setReturnValue} 的那条会把后面的短路掉（1.11.1.2 修）。</p>
 */
public final class BadSoyokokodaTargeting {

    /** 与宿主狙击枪一致的射程。 */
    private static final double RANGE = 200.0;

    private BadSoyokokodaTargeting() {
    }

    /**
     * 换掉原来的射线结果；不该穿墙就原样返回。
     *
     * <p>只有 {@link SniperAmmo#PIERCING} 会走进下面的替换逻辑。第 271 项的
     * {@link SniperAmmo#EXPLOSIVE} <b>刻意留在原样返回这一侧</b>：爆破弹要的正是
     * "打到墙上时拿到那一格方块"，穿墙射线只会把墙穿过去、永远打不到墙。</p>
     *
     * @param original 宿主算出来的那个结果（会被方块挡住的那份）
     */
    public static HitResult adjust(Player user, HitResult original) {
        if (user == null) {
            return original;
        }
        ItemStack rifle = user.getMainHandItem();
        if (!rifle.is(TMMItems.SNIPER_RIFLE) || SniperAmmo.peek(rifle) != SniperAmmo.PIERCING) {
            return original;
        }
        if (!BadSoyokokodaRole.isBadSoyokokoda(user)) {
            return original;
        }
        Vec3 eye = user.getEyePosition();
        Vec3 view = user.getViewVector(1.0f);
        Vec3 end = eye.add(view.scale(RANGE));
        AABB box = user.getBoundingBox().expandTowards(view.scale(RANGE)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(user.level(), user, eye, end, box,
                BadSoyokokodaTargeting::isValidTarget);
        return hit != null ? hit : original;
    }

    private static boolean isValidTarget(Entity entity) {
        return entity instanceof Player player && GameUtils.isPlayerAliveAndSurvival(player);
    }
}
