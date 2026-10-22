package com.mozzarella.mixin;

import java.util.UUID;

import com.mozzarella.role.ClusterChangeGuard;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SRERoleWorldComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拦住"把玩家变换成集群"的写入。
 *
 * <p>宿主所有换职业都汇聚到 {@code SRERoleWorldComponent#addRole(UUID, SRERole, boolean)}：
 * {@code RoleUtils#changeRole(...)}（失忆患者选职业、赌徒摇职业、中立领袖给追随者换杀手职业、
 * 亡灵法师复活选职业、管理员 {@code /changeRole} 等）与 {@code setRoles(...)} 最终都调它。
 * 在这里 HEAD 拦一道，等于对"所有来源"生效，不用逐个职业去打补丁。</p>
 *
 * <p>放行的情况（判定在 {@link ClusterChangeGuard#blocksChange}）：开局首次分配、
 * 轮抽占位 {@code wifi:custom_pending} 阶段发真职业、本来就是集群的重复写入。
 * ⚠️ 与其它注入一样，注入失败是静默的（{@code require = 0}），届时集群又会重新可被变换。</p>
 */
@Mixin(value = SRERoleWorldComponent.class, remap = false)
public class ClusterChangeBlockMixin {

    @Inject(method = "addRole(Ljava/util/UUID;Lio/wifi/starrailexpress/api/SRERole;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$blockClusterChange(UUID player, SRERole role, boolean sync, CallbackInfo ci) {
        // mixin 里不能直接引用目标类的成员，用 (Object) this 转换拿公开 API
        SRERoleWorldComponent self = (SRERoleWorldComponent) (Object) this;
        SRERole current = player == null ? null : self.getRole(player);
        if (ClusterChangeGuard.blocksChange(current, role)) {
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "Cluster change blocked: {} ({}) -> cluster is not allowed to be produced by role changes",
                    player, current == null ? "null" : current.identifier().toString());
            ci.cancel();
        }
    }
}
