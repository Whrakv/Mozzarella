package com.mozzarella.client.mixin;

import com.mozzarella.client.PigBoClientState;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.PigBoWhipLeftPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 鼠标左键超过普通触及距离时单独请求；服务端再次验证射程、身份和视线。 */
@Mixin(Minecraft.class)
public class PigBoWhipLeftReachMixin {
    @Shadow public net.minecraft.client.player.LocalPlayer player;
    @Shadow public net.minecraft.world.phys.HitResult hitResult;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void mozzarella$extendedLeftReach(CallbackInfoReturnable<Boolean> cir) {
        if (player == null || !player.getMainHandItem().is(ModItems.EARTH_WHIP)
                || hitResult instanceof EntityHitResult) return;
        double reach = Math.max(1, MozzarellaConfig.get().pigBoWhipLeftRange);
        if (reach <= 3.0) return;
        var result = ProjectileUtil.getHitResultOnViewVector(player,
                entity -> entity instanceof Player p && p != player && p.isAlive(), reach);
        if (!(result instanceof EntityHitResult entityHit) || !(entityHit.getEntity() instanceof Player target)
                || player.distanceTo(target) <= 3.0 || !PigBoClientState.isConverted(target.getUUID())
                || !player.hasLineOfSight(target)) return;
        ClientPlayNetworking.send(new PigBoWhipLeftPayload(target.getId()));
        player.swing(InteractionHand.MAIN_HAND);
        cir.setReturnValue(true);
    }
}
