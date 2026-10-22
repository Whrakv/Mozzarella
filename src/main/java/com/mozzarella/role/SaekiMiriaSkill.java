package com.mozzarella.role;

import java.util.function.Predicate;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 佐伯米莉亚唯一的技能：【魔法·互换】。<b>要按住</b>。
 *
 * <p>宿主的技能框架其实早就支持长按：{@code Builder.continuous(intervalTicks)} 一开，
 * 客户端每刻会补发一个 {@code Phase.HOLD}（{@code ClientAbilityHandler.tickContinuousInput}），
 * 服务端照常派发到 handler。<b>宿主自己一个角色都没用过这条路</b>，我们是头一个。</p>
 *
 * <p>用它有两条硬约束，都写在 {@code useUnified} 里：</p>
 * <ul>
 *   <li><b>PRESS 必须返回 true</b>，HOLD 才会来。因为 {@code shouldRunHold} 认的是
 *       {@code markSkillUsed} 时记下的 {@code castingSkill}，PRESS 返回 false 就没有下文了。
 *       代价是冷却在<b>按下的那一刻</b>就记了账——所以蓄力半途作废时得自己把冷却退回去。</li>
 *   <li><b>HOLD 必须返回 false</b>。此时技能正冷着（{@code skillReady} 为假），返回 true 会
 *       走到 {@code stopCasting} 那一支，HOLD 当场断供，蓄力永远也满不了。</li>
 * </ul>
 *
 * <p>还有一条是"没有"带来的：{@code Phase.RELEASE} <b>根本不进 handler</b>
 * （框架在调用之前就 return 了），所以"松手"只能靠数——见 {@link SaekiMiriaSwap} 里的
 * {@code HOLD_GRACE_TICKS}。</p>
 */
public final class SaekiMiriaSkill {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "miria_swap");

    private SaekiMiriaSkill() {
    }

    public static void register(SRERole role) {
        MozzarellaConfig cfg = MozzarellaConfig.get();

        RoleSkill.Definition swap = RoleSkill.skill(ID, "skill.mozzarella.miria.swap", ctx -> {
            if (ctx.phase() == RoleSkill.Phase.PRESS) {
                return SaekiMiriaSwap.onPress(ctx.player());
            }
            if (ctx.phase() == RoleSkill.Phase.HOLD) {
                return SaekiMiriaSwap.onHold(ctx.player());
            }
            return false;
        })
                .continuous(1)  // 每刻一次 HOLD：蓄力进度就是这么数出来的
                .cooldownSeconds(cfg.saekiMiriaCooldownSeconds)
                .customAnnounce(SkillCooldowns.live(c -> c.saekiMiriaCooldownSeconds))
                .showOnHud(true)
                .build();

        RoleSkill.register(role, swap);
    }

    // ==================== 瞄准 ====================

    /**
     * 准心前方 {@code range} 格内的<b>可施法对象</b>——活着的玩家，或者一具能用来施展
     * 【未完成的心愿】的尸体（见 {@link SaekiMiriaWish#isUsableCorpse}）。两者共用同一条射线，
     * 取最近的命中：指到活人就正常互换，指到尸体就走心愿。
     *
     * <p><b>只找实体，不看方块</b>——投稿明写"能够隔着墙壁使用"，所以这条射线穿墙而过，
     * 不做视线复核。</p>
     */
    public static Entity aimAny(ServerPlayer miria, double range) {
        Predicate<Entity> filter = e -> e != miria
                && ((e instanceof Player p && GameUtils.isPlayerAliveAndSurvival(p))
                        || SaekiMiriaWish.isUsableCorpse(e));
        Vec3 eye = miria.getEyePosition();
        Vec3 view = miria.getViewVector(1.0f);
        Vec3 end = eye.add(view.scale(range));
        AABB box = miria.getBoundingBox().expandTowards(view.scale(range)).inflate(1.0);
        HitResult hit = ProjectileUtil.getEntityHitResult(miria.level(), miria, eye, end, box, filter);
        if (hit instanceof EntityHitResult ehr) {
            return ehr.getEntity();
        }
        return null;
    }
}
