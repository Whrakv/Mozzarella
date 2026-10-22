package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.scoreboard.PigLeaderboard;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides only the leaderboard's cosmetic head while its wearer is invisible. */
@Mixin(CustomHeadLayer.class)
public abstract class TopPigInvisibleHeadMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$hideInvisiblePigHead(PoseStack poses, MultiBufferSource buffers,
            int light, LivingEntity wearer, float limbSwing, float limbSwingAmount,
            float partialTick, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (wearer instanceof Player && (wearer.isInvisible() || wearer.hasEffect(MobEffects.INVISIBILITY))
                && PigLeaderboard.isPigHead(wearer.getItemBySlot(EquipmentSlot.HEAD))) {
            ci.cancel();
        }
    }
}
