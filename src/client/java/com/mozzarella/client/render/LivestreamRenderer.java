package com.mozzarella.client.render;

import com.mozzarella.entity.LivestreamEntity;
import com.mozzarella.item.ModItems;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 直播设备的渲染：把一张自拍照立在原地缓慢自转，充当摄像机的外观。
 *
 * <p>没有为它单独建模——复用照片物品的渲染就足以让人一眼认出这是可可的东西，
 * 也省掉一套模型层与贴图。</p>
 */
public class LivestreamRenderer extends EntityRenderer<LivestreamEntity> {

    private final ItemRenderer itemRenderer;
    private final ItemStack icon = new ItemStack(ModItems.COCO_PHOTO);

    public LivestreamRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(LivestreamEntity entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        poseStack.translate(0, 0.8, 0);
        // 出镜时转得快些，远远就能看出"正在拍她"。
        float spin = (entity.tickCount + partialTick) * (entity.isOnCamera() ? 8.0F : 3.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.scale(1.4F, 1.4F, 1.4F);
        itemRenderer.renderStatic(icon, ItemDisplayContext.GROUND, light,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId());
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LivestreamEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
