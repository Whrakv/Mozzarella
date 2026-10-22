package com.mozzarella.client.mixin;

import com.mozzarella.client.ViletaClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【迷魇之主】：<b>维蕾塔看不见任何玩家的手持物</b>（自己的照常显示）。
 *
 * <p>手持物是由 {@code ItemInHandLayer} 这个渲染层画的（主手 + 副手都走它），
 * 所以在这一层 HEAD 直接 cancel 就行：整层不画，等于"看不见别人手里的东西"，
 * 但实体本身、盔甲、名字全都照旧（不碰 {@code EntityRenderer}，避免把轮廓那趟一起挡掉）。
 *
 * <p>只针对**别的玩家**：盔甲架也挂这一层，但用户口径是"玩家的手持物"，所以按 {@code Player} 卡。</p>
 */
@Mixin(ItemInHandLayer.class)
public abstract class ViletaHeldItemHideMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mozzarella$viletaCannotSeeHeldItem(PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player other)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (other == client.player) {
            return;
        }
        if (ViletaClient.localPlayerIsVileta()) {
            ci.cancel();
        }
    }
}
