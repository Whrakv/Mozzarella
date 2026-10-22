package com.mozzarella.mixin;

import java.util.HashMap;
import java.util.UUID;
import java.util.function.BiConsumer;

import com.mozzarella.role.MeituanRole;

import io.wifi.starrailexpress.api.SRERole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 复仇者（{@code noellesroles:avenger}）随机挑选"保护对象"时排除外卖员
 * （用户 2026/10/3 需求："令外卖员不会是复仇者的保护对象"）。
 *
 * <p>宿主的 {@code AvengerRoleData#bindRandomTarget} 把候选池写成一条
 * <b>内联 lambda</b>（{@code gameWorld.getRoles().forEach((uuid, role) -> ...)}），
 * 过滤条件是 {@code role.isInnocent() || (role.isNeutrals() && !role.isNeutralForKiller())}；
 * 外卖员是我们的中立职业（{@code isNeutrals() = true}、未设置 {@code isNeutralForKiller}），
 * 于是被算成"该被复仇者保护的无辜者"。</p>
 *
 * <p>为什么不改 {@code MeituanRole} 的阵营标记：{@code isNeutralForKiller} 会被宿主整套胜利判定
 * （{@code SREMurderGameMode} 的胜负归属）读到，为了这一条需求动它等于改外卖员的胜负口径。
 * 所以这里只在"复仇者抽保护对象"这一处动手。</p>
 *
 * <p>注入点的选择：过滤逻辑在编译期生成的 lambda 体（{@code lambda$bindRandomTarget$0}）里，
 * 按方法名注入会绑死在编译器给 lambda 起的编号上；而 {@code forEach} 的调用点在
 * {@code bindRandomTarget} 本体里、且整个类只有这一处 {@code HashMap.forEach}
 * ——把消费者包一层、跳过外卖员，既精确又不依赖 lambda 命名。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.role_data.innocence.AvengerRoleData", remap = false)
public abstract class AvengerMeituanTargetMixin {

    @Redirect(method = "bindRandomTarget", at = @At(value = "INVOKE",
            target = "Ljava/util/HashMap;forEach(Ljava/util/function/BiConsumer;)V"), require = 1)
    private void mozzarella$skipMeituan(HashMap<UUID, SRERole> roles, BiConsumer<UUID, SRERole> consumer) {
        roles.forEach((uuid, role) -> {
            if (!MeituanRole.isMeituan(role)) {
                consumer.accept(uuid, role);
            }
        });
    }
}
