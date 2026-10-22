package com.mozzarella.client;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.JudasShadowClientState;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 调试渲染：遁影中的堕化犹大（含自己）的<b>受击判定箱</b>轮廓（Bug 1.12.2.21 新增调试配置
 * {@code judasShadowHitboxDebug}，默认关）。配合 168 修订用：确认判定箱仍是贴地 0.6 高的
 * 爬行箱、只有视线高度是站立。纯客户端、仅本地生效。
 */
public final class JudasShadowHitboxRenderer {

    private JudasShadowHitboxRenderer() {
    }

    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST
                .register(JudasShadowHitboxRenderer::render);
    }

    private static void render(WorldRenderContext ctx) {
        if (!MozzarellaConfig.get().judasShadowHitboxDebug) {
            return;
        }
        if (ctx.world() == null || ctx.camera() == null) {
            return;
        }
        PoseStack pose = ctx.matrixStack();
        pose.pushPose();
        Vec3 cam = ctx.camera().getPosition();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var vc = ctx.consumers().getBuffer(RenderType.lines());
        for (Player p : ctx.world().players()) {
            if (!JudasShadowClientState.isInShadow(p.getUUID())) {
                continue;
            }
            // 判定箱本体（贴地 0.6 高）+ 0.02 膨胀便于看清
            AABB box = p.getBoundingBox().inflate(0.02);
            LevelRenderer.renderLineBox(pose, vc, box, 0.95f, 0.9f, 0.1f, 1.0f);
        }
        pose.popPose();
    }
}
