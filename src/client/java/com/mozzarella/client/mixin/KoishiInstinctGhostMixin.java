package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.role.KoishiRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 小透明（{@code noellesroles:ghost}）对<b>古明地恋的直觉</b>不可见（1.14.0.0 问题修复第 3 项）。
 *
 * <h3>为什么不走 {@code CommonInstinctEvents}</h3>
 * <p>恋恋的着色确实是我们自己挂在 {@code CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT} 上的，
 * 但那条路径只是"提前给个颜色"：宿主 {@code InstinctManager#getInstinctHighlight} 拿到结果后
 * <b>只判断 {@code isCustom()}</b>——返回 {@code no()}／{@code pass()} 之类都会继续往下走宿主的默认分支，
 * 仍然可能画出轮廓。要"彻底不给高亮"，唯一可靠的是在方法 <b>HEAD 短路</b>并返回
 * {@code OptionalInt.empty()}（与 {@link WormInstinctXrayMixin} 同一范式）。</p>
 *
 * <p>判定：观察者是恋恋类职业、目标是玩家、目标当前职业是 ghost → 直接返回"无高亮"。
 * 其它情况一律不干预（旁观者透视、其它职业的直觉照旧）。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public class KoishiInstinctGhostMixin {

    @Inject(
            method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$hideGhostFromKoishi(Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || SREClient.gameComponent == null) {
            return;
        }
        if (!(target instanceof Player targetPlayer) || targetPlayer == self) {
            return;
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        if (viewerRole == null || !KoishiRole.isKoishiLike(viewerRole)) {
            return;
        }
        SRERole targetRole = SREClient.gameComponent.getRole(targetPlayer);
        if (targetRole != null && ModRoles.GHOST_ID.equals(targetRole.identifier())) {
            cir.setReturnValue(OptionalInt.empty()); // 小透明：恋恋的直觉也看不见
        }
    }
}
