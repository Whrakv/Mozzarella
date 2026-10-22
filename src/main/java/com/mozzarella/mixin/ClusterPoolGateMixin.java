package com.mozzarella.mixin;

import java.util.function.Predicate;

import com.mozzarella.role.ClusterSpawnControl;

import io.wifi.starrailexpress.api.SRERole;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「集群闸门」与「新职业限时权重」的<b>施加时刻</b>钉在"建池读取配置的那一刻"。
 *
 * <p>为什么需要这一钩子：宿主的角色池在 {@code RoleAssignmentPool#createInternal} 里
 * <b>一次性</b>读走角色权重（{@code HarpyModLoaderConfig.roleWeights} / {@code ModdedWeights}）与
 * {@code Harpymodloader.ROLE_MAX}（构造后就是对象内快照，整局不再读）。而这个构造发生在
 * {@code GameUtils#initializeGame} → {@code gameMode.initializeGame} → 各模式的
 * {@code initializeRolePool}，即 <b>{@code GameInitializeEvent} 之后的同一个 tick</b>。</p>
 *
 * <p>问题是 {@code GameInitializeEvent} 按监听器注册顺序调用，宿主的 {@code InitModRolesMax}
 * 会用 {@code getRoundMaxCount} 的结果覆盖 {@code ROLE_MAX}：如果本模组排在它前面，
 * "不通过 → ROLE_MAX = 0"就会被冲掉。在这里（HEAD）再施加一次，一定晚于宿主算上限、
 * 也一定早于读取，于是闸门不再依赖 Fabric 的加载顺序。轮抽模式（闪电／单选）同样走
 * {@code RoleAssignmentPool.create}，因此一并覆盖。</p>
 *
 * <p>闸门没触发时本钩子是空操作（判空在 {@link ClusterSpawnControl#applyBeforePoolBuild} 里）。
 * {@code require} 用默认值 0：万一宿主改签名导致注入失败，静默降级为"就地施加"的老行为。</p>
 *
 * <p><b>⚠️ 回调类型不能写错</b>：{@code createInternal} 是
 * {@code private static RoleAssignmentPool createInternal(String, Predicate<SRERole>, boolean)}
 * ——<b>有返回值</b>，所以处理函数最后一个参数必须是
 * {@code CallbackInfoReturnable<RoleAssignmentPool>} 而不是 {@code CallbackInfo}。
 * 写错的后果不是"注入失败被跳过"，而是 <b>Mixin APPLY 直接抛异常、整个游戏在这一刻崩溃</b>
 * （1.14.0.0-alpha.6~/7~/8 就是这么炸的：`InvalidInjectionException: … CallbackInfoReturnable is required!`
 * 在 SRE 建杀手池加载该类时抛出）。改这个方法签名时先用
 * {@code javap -p -cp libs/star_rail_express-<ver>.jar org.agmas.harpymodloader.modded_murder.RoleAssignmentPool}
 * 确认返回值。</p>
 */
@Mixin(value = RoleAssignmentPool.class, remap = false)
public class ClusterPoolGateMixin {

    @Inject(method = "createInternal", at = @At("HEAD"), remap = false)
    private static void mozzarella$applyClusterGate(String poolName, Predicate<SRERole> filter,
            boolean allowUnlimitedRepeats, CallbackInfoReturnable<RoleAssignmentPool> cir) {
        // 两个都挂在"建池读取点"：在池子读 ROLE_MAX / 权重表之前把它们改成本局应有的样子
        com.mozzarella.role.NewRoleBoost.applyBeforePoolBuild(poolName);
        ClusterSpawnControl.applyBeforePoolBuild(poolName);
    }
}
