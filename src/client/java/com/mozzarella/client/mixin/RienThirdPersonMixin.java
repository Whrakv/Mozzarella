package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mozzarella.client.RienClient;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.rien.RienRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Handle the scythe before NEA's generic held-item overrides. Other items keep their normal path.
@Mixin(value = ItemInHandLayer.class, priority = 1200)
public abstract class RienThirdPersonMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$rienOverhead(LivingEntity player, ItemStack stack, ItemDisplayContext context,
            HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(stack.getItem() instanceof RienWeaponItem item) || item.form != RienRules.SCYTHE) return;
        boolean charge = RienClient.isChargingScythe(player);
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float slash = RienClient.slashProgress(player.getUUID(), partial);
        if (!charge && slash < 0) return;
        pose.pushPose();
        // This layer uses player-model coordinates (head is negative Y).
        if (charge) {
            pose.translate(0, -.75, 0);
            pose.mulPose(Axis.YP.rotationDegrees(RienClient.chargeAngle(player, partial)));
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        } else {
            pose.translate(0, -.25 + slash * .6, -.4);
            pose.mulPose(Axis.ZP.rotationDegrees(-110 + slash * 230));
            pose.mulPose(Axis.XP.rotationDegrees(-15));
        }
        Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, context, arm == HumanoidArm.LEFT,
                pose, buffers, player.level(), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, player.getId());
        pose.popPose(); ci.cancel();
    }
}
