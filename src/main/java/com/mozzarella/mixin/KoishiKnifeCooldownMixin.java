package com.mozzarella.mixin;

import com.mozzarella.role.KoishiKnifeTracker;
import com.mozzarella.role.KoishiRole;
import com.mozzarella.role.LooseKoishiRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 古明地恋的刀冷却——在 {@code KnifeStabPayload$Receiver.receive} 的 HEAD 高优先级接管全部流程，
 * 把固定冷却替换为 {@link KoishiKnifeTracker} 的动态冷却（每命中按配置百分比缩减，绝境信徒再减半），
 * 并把刀命中上报给 {@link KoishiRole#notifyKnifeHit}（重置无聊计时）。
 * 仅当攻击者是古明地恋时接管，其余情况放行给原接收器。
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public class KoishiKnifeCooldownMixin {

    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/KnifeStabPayload;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void applyKoishiCooldown(KnifeStabPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        ServerPlayer attacker = context.player();
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(attacker.level());
        if (gw == null || !gw.isRunning()) {
            return;
        }
        SRERole attackerRole = gw.getRole(attacker);
        if (attackerRole == null || !KoishiRole.isKoishiLike(attackerRole)) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(attacker)) {
            return;
        }

        var target = attacker.level().getEntity(payload.target());
        if (!(target instanceof ServerPlayer victim)) {
            return; // 无有效目标——不冷却（匹配原接收器）
        }
        if (victim.distanceTo(attacker) > 3.0) {
            return; // 距离超限——不冷却（匹配原接收器）
        }
        if (!attackerRole.onUseKnifeHit(attacker, victim)) {
            return;
        }
        GameUtils.killPlayer(victim, true, attacker, GameConstants.DeathReasons.KNIFE);
        victim.playSound(TMMSounds.ITEM_KNIFE_STAB, 1f, 1f);
        attacker.swing(InteractionHand.MAIN_HAND);

        // 刀命中即缩减冷却并重置无聊计时（不要求真正击杀，隔盾命中也算）
        KoishiKnifeTracker.onHit(attacker.getUUID());
        KoishiRole.notifyKnifeHit(attacker.getUUID());

        // 动态冷却：基础值按命中次数线性递减，绝境信徒激活时再减半（创造模式跳过，与原接收器一致）。
        // 恋跳·古明地恋（1.13）：刀没有击杀冷却——命中后直接不加冷却。
        if (!attacker.isCreative() && !LooseKoishiRole.ID.equals(attackerRole.identifier())) {
            attacker.getCooldowns().addCooldown(TMMItems.KNIFE,
                    KoishiKnifeTracker.computeCooldown(attacker.getUUID(),
                            isDesperateFaithActivated(attacker)));
        }

        ci.cancel();
    }

    /** 仅当绝境信徒已触发（该玩家是场上最后一位杀手）时返回 true。 */
    private static boolean isDesperateFaithActivated(ServerPlayer player) {
        return org.agmas.noellesroles.role.TraitorAndModifiers.DESPERATE_FAITH_ACTIVATED
                .contains(player.getUUID());
    }
}
