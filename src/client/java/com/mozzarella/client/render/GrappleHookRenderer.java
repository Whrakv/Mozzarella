package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mozzarella.entity.GrappleHookEntity;
import com.mozzarella.item.ModItems;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 钩索实体渲染：沿飞行方向朝向渲染钩索物品，粒子尾迹由实体 tick 发出。
 */
public class GrappleHookRenderer extends EntityRenderer<GrappleHookEntity> {

    private final net.minecraft.client.renderer.entity.ItemRenderer itemRenderer;

    public GrappleHookRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.itemRenderer = ctx.getItemRenderer();
    }

    @Override
    public void render(GrappleHookEntity entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getXRot() + 90));
        ItemStack stack = ModItems.GRAPPLE_HOOK.getDefaultInstance();
        this.itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), 0);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(GrappleHookEntity entity) {
        return ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/item/grapple_hook.png");
    }
}
