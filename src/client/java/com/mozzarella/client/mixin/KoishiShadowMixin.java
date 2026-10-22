package com.mozzarella.client.mixin;

import com.mozzarella.client.KoishiExposureTracker;
import com.mozzarella.role.KoishiRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 隐身渲染：未暴露的观察者不渲染古明地恋的影子。 */
@Mixin(EntityRenderDispatcher.class)
public class KoishiShadowMixin {

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$hideKoishiShadow(
            com.mojang.blaze3d.vertex.PoseStack ps,
            net.minecraft.client.renderer.MultiBufferSource buf,
            Entity entity, float opacity, float tickDelta,
            net.minecraft.world.level.LevelReader level, float radius,
            CallbackInfo ci) {
        if (!(entity instanceof Player target)) {
            return;
        }
        if (target.isInvisible()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || target == client.player) {
            return;
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return;
        }
        SRERole role = SREClient.gameComponent.getRole(target);
        if (role == null || !KoishiRole.isKoishiLike(role)) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(client.player)) {
            return;
        }

        // 杀手阵营 / 亡命徒 / 普通恋恋（自己）：不隐藏影子。
        // Bug 修复 52：恋跳·古明地恋不豁免（恋跳恋之间按无意识被动计算）。
        SRERole viewerRole = SREClient.gameComponent.getRole(client.player);
        if (viewerRole != null) {
            var viewerId = viewerRole.identifier();
            if ((!viewerRole.isInnocent() && viewerRole.canUseKiller()
                    && !viewerRole.identifier().equals(org.agmas.noellesroles.role.ModRoles.LOST_KILLER_ID))
                    || viewerId.equals(TMMRoles.LOOSE_END.identifier())
                    || viewerId.equals(KoishiRole.ID)) {
                return;
            }
        }

        if (client.player.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)) {
            ci.cancel();
            return;
        }
        if (KoishiExposureTracker.isExposed(target.getUUID(), client.player.getUUID())) {
            return;
        }
        if (client.player.distanceTo(target) > KoishiRole.passiveRadius()) {
            ci.cancel();
        }
    }
}
