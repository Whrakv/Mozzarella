package com.mozzarella.client.mixin;

import com.mozzarella.client.KoishiExposureTracker;
import com.mozzarella.role.KoishiRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 隐身渲染：未暴露的观察者不渲染古明地恋实体。 */
@Mixin(LivingEntityRenderer.class)
public class KoishiRenderDistanceMixin {

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$hideKoishi(net.minecraft.world.entity.LivingEntity entity,
            float yaw, float tickDelta,
            com.mojang.blaze3d.vertex.PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource bufferSource,
            int light, CallbackInfo ci) {
        if (!(entity instanceof Player target)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        if (target == client.player) {
            return;
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return;
        }

        SRERole role = SREClient.gameComponent.getRole(target);
        if (role == null || !KoishiRole.isKoishiLike(role)) {
            return;
        }
        if (target.isInvisible()) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(client.player)) {
            return;
        }

        // 杀手阵营 / 亡命徒 / 普通恋恋（自己）：永久可见。
        // Bug 修复 52：恋跳·古明地恋<b>不</b>在豁免之列——恋跳恋之间按无意识被动计算，
        // 只有隔墙（无视线）时互相透视（见 MozzarellaClient 的隔墙透视钩子）。
        SRERole viewerRole = SREClient.gameComponent.getRole(client.player);
        if (viewerRole != null) {
            var viewerId = viewerRole.identifier();
            if ((!viewerRole.isInnocent() && viewerRole.canUseKiller()
                    && !viewerRole.identifier().equals(org.agmas.noellesroles.role.ModRoles.LOST_KILLER_ID))
                    || viewerId.equals(TMMRoles.LOOSE_END.identifier())
                    || viewerId.equals(KoishiRole.ID)) {
                return;
            }
            // Bug 修复 70：恋跳恋隔墙互视——透视轮廓挂在实体渲染上，实体被取消渲染轮廓就画不出来，
            // 所以"两恋跳恋之间无视线"时必须照常渲染（发不发光由隔墙透视钩子决定）。
            if (com.mozzarella.role.LooseKoishiRole.isLooseKoishi(viewerRole)
                    && com.mozzarella.role.LooseKoishiRole.isLooseKoishi(role)
                    && !client.player.hasLineOfSight(target)) {
                return;
            }
        }

        if (client.player.hasEffect(ModEffects.SAFE_TIME)) {
            ci.cancel();
            return;
        }

        if (KoishiExposureTracker.isExposed(target.getUUID(), client.player.getUUID())) {
            return;
        }

        ci.cancel();
    }
}
