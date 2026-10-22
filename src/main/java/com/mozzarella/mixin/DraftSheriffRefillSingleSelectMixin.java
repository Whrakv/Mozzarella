package com.mozzarella.mixin;

import io.wifi.starrailexpress.game.modes.funny.rotation.SingleSelectDraftState;
import net.minecraft.server.level.ServerLevel;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 单选轮抽：补上宿主漏掉的警卫上限设置。闪电轮抽的同款修复见
 * {@link DraftSheriffRefillLightningMixin}。
 *
 * <p>宿主的警方补位角色是警卫（sheriff），靠 {@code setRoleMaximum(SHERIFF_ID, 100)} 允许其重复
 * 抽取来填满警方名额。普通谋杀模式在 {@code SREMurderGameMode#startGame} 里于建池<b>之前</b>设好
 * 了这个上限，但两个轮抽模式的 {@code initializeRolePool} 都没设——它唯一的调用点在
 * {@code SREMurderGameMode#getAllRoles} 内部，而那时 {@code RoleAssignmentPool.create} 已经把
 * {@code ROLE_MAX} 快照进 countMap 了，晚了一步。</p>
 *
 * <p>于是轮抽建池时警卫上限仍是默认 1，警方池总容量 = 池中不同警职业的个数。ban 掉若干警职业后
 * 容量不足，{@code RoleAssignmentPool.selectRoles} 抽空后静默少给（重试 3 次全落空，不报错也不
 * 兜底），而收尾的 {@code adjustRemainingRoles} 只能从 rolePool 里已有的剩余警补位、不会新造警卫，
 * 缺口就永久留下了。</p>
 *
 * <p>注意 {@code ROLE_MAX} 是全局静态且不清空，所以先玩过一局普通谋杀模式的会话里轮抽是正常的
 * ——这也是该 bug 时有时无的原因。</p>
 *
 * <p><b>这里刻意不抽公共方法</b>：mixin 包内的类不能被直接引用（Mixin 会把包内一切都当 mixin
 * 处理），抽出去再调用会在运行时抛 {@code IllegalClassLoadError}。两个 mixin 各自内联这一行。</p>
 */
@Mixin(value = SingleSelectDraftState.class, remap = false)
public class DraftSheriffRefillSingleSelectMixin {

    @Inject(method = "initializeRolePool(Lnet/minecraft/server/level/ServerLevel;)V",
            at = @At("HEAD"), remap = false)
    private void mozzarella$raiseSheriffMax(ServerLevel world, CallbackInfo ci) {
        Harpymodloader.setRoleMaximum(ModRoles.SHERIFF_ID, 100);
    }
}
