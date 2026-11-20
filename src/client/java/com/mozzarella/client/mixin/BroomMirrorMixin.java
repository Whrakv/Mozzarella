package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.BroomMirrorModel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2.5.2：画<b>别人</b>的手持物时，把【扫帚】/【魔法扫帚】换成水平镜像的那份模型。
 *
 * <p>为什么拦在这里：{@code ItemRenderer#render} 只知道显示位（第一/第三人称、左右手），
 * <b>不知道这一帧画的是谁的胳膊</b>——而"别人看翻转、自己看原样"的分界线正是"这是谁的视角"。
 * {@code ItemInHandLayer#renderArmWithItem} 的第一个参数就是被渲染的实体，
 * 拿它和本地玩家比一下即可，比完就把这一只手交给 {@code ItemRenderer} 用镜像模型重画一遍。</p>
 *
 * <p>第一人称不走这里（走 {@code ItemInHandRenderer}），所以"本人视角保持原朝向"天然成立；
 * 自己在第三人称里看到的也是原样，只有别人看你时才翻转。</p>
 */
@Mixin(ItemInHandLayer.class)
public abstract class BroomMirrorMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void mozzarella$othersSeeMirroredBroom(LivingEntity entity, ItemStack stack,
            ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player) {
            return; // 自己看自己：保持素材原朝向
        }
        BakedModel mirrored = BroomMirrorModel.mirroredFor(stack);
        if (mirrored == null) {
            return;
        }
        mc.getItemRenderer().render(stack, displayContext, arm == HumanoidArm.LEFT,
                poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY, mirrored);
        ci.cancel();
    }
}
