package com.mozzarella.mixin;

import com.mozzarella.role.HaiqingRole;
import com.mozzarella.role.ViletaRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 命运少女与维蕾塔对职业转化的双向隔离：拦截宿主统一的转化入口
 * {@link RoleUtils#changeRole(Player, SRERole, boolean, boolean, boolean)}——赌徒、傀儡师、
 * 黑手党招募、仰慕者、念旧者、难民、Monokuma、秃鹫（吃满尸体变随机杀手）等所有会改变职业的
 * 机制都汇聚到此方法。
 *
 * <ul>
 *   <li><b>不被夺舍</b>：被转化玩家<b>当前是命运少女或维蕾塔</b>时直接取消，保持原身份。</li>
 *   <li><b>不被变出</b>：转化<b>目标职业是命运少女或维蕾塔</b>时（如秃鹫随机抽到），改判为
 *       宿主兜底的普通杀手 {@link TMMRoles#KILLER}——这两个职业只能开局分配，不能由转化产生。</li>
 * </ul>
 *
 * <p>命运少女自己的【交换】走 {@code SREGameWorldComponent#addRole}（不经 changeRole），
 * 两条规则都不影响它。</p>
 *
 * <p><b>5 参与 7 参两版都要挂</b>（宿主 4.4.0 正式版起，重载链是
 * 2 参 → 3 参 → 4 参 → 5 参 → <b>7 参</b>；早前的 6 参版已被删除，1.13.1.5 随之改挂 7 参）。
 * 5 参那一版只是往下委托的一环，不再是唯一汇聚点——黑手党的
 * {@code MafiaManager.onGodfatherDeath}（教父死后把家族成员变回原职业）就直接调最全的那版。
 * 两版一起挂才是真的封死。</p>
 *
 * <p>5 参调用会让两版的钩子各跑一次：取消在 5 参那层就发生了，7 参那层根本不会执行；
 * 改目标职业是幂等的（改过一次之后就不再是这两个职业），跑两次没有副作用。</p>
 */
@Mixin(value = RoleUtils.class, remap = false)
public class HaiqingConversionImmuneMixin {

    /**
     * 这个职业是否免疫转化。/changeRole 命令的窗口期（见 Bug 75）只对命运少女开放，
     * 维蕾塔任何时候都不参与转化。
     */
    private static boolean mozzarella$immune(SRERole role) {
        if (role == null) {
            return false;
        }
        if (ViletaRole.ID.equals(role.identifier())) {
            return true;
        }
        return HaiqingRole.ID.equals(role.identifier())
                && !com.mozzarella.role.HaiqingConversionGate.isAllowConvertToHaiqing();
    }

    /** 命运少女/维蕾塔不被夺舍：当前是其中之一则取消转化。 */
    @Inject(
            method = "changeRole(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;ZZZ)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void mozzarella$blockHaiqingConversion(Player player, SRERole role,
            boolean record, boolean addStats, boolean clearOldItems, CallbackInfo ci) {
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (mozzarella$immune(gameWorld.getRole(player))) {
            ci.cancel();
        }
    }

    /** 同上，挂 7 参版——宿主内部已有直接调 7 参的路子（黑手党教父死亡还原等）。 */
    @Inject(
            method = "changeRole(Lnet/minecraft/world/entity/player/Player;"
                    + "Lio/wifi/starrailexpress/api/SRERole;ZZZZZ)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void mozzarella$blockHaiqingConversion7(Player player, SRERole role,
            boolean record, boolean addStats, boolean clearOldItems, boolean noEventCall, boolean syncNow,
            CallbackInfo ci) {
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (mozzarella$immune(gameWorld.getRole(player))) {
            ci.cancel();
        }
    }

    /** 命运少女/维蕾塔不被变出：转化目标是其中之一则替换为普通杀手。 */
    @ModifyVariable(
            method = "changeRole(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;ZZZ)V",
            at = @At("HEAD"), argsOnly = true, remap = false)
    private static SRERole mozzarella$blockConvertToHaiqing(SRERole role) {
        return mozzarella$immune(role) ? TMMRoles.KILLER : role;
    }

    /** 同上，挂 7 参版。 */
    @ModifyVariable(
            method = "changeRole(Lnet/minecraft/world/entity/player/Player;"
                    + "Lio/wifi/starrailexpress/api/SRERole;ZZZZZ)V",
            at = @At("HEAD"), argsOnly = true, remap = false)
    private static SRERole mozzarella$blockConvertToHaiqing7(SRERole role) {
        return mozzarella$immune(role) ? TMMRoles.KILLER : role;
    }
}
