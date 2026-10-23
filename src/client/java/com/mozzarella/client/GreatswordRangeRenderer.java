package com.mozzarella.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.GreatswordItem;
import com.mozzarella.item.ModItems;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 小骑士三四【大剑】蓄力时的攻击范围指示（Bug 修复 30：改为<b>从脚底延伸的地面范围圈</b>）：
 * 蓄力期间在脚底画一个半径随蓄力从 2 格涨到最大距离的圆环（未满蓄力绿色 → 满蓄力红色），
 * 射程内的玩家仍高亮其碰撞箱线框——未达秒杀阈值 = 黄色，已达 = 红色。
 *
 * <p>纯客户端表现，判定仍以服务端 {@code GreatswordItem} 为准；公式与物品侧保持一致
 * （蓄力比例 → 距离线性插值，阈值 = 蓄满的一半）。</p>
 */
public final class GreatswordRangeRenderer {

    /** 与 {@code GreatswordItem.MIN_RANGE} 保持一致。 */
    private static final double MIN_RANGE = 2.0;

    /** 地面圈每圈顶点数。 */
    private static final int CIRCLE_SEGMENTS = 48;

    private GreatswordRangeRenderer() {
    }

    public static void render(WorldRenderContext ctx) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) {
            return;
        }
        Player self = client.player;
        ItemStack held = self.getMainHandItem();
        if (!(held.getItem() instanceof GreatswordItem) || !self.isUsingItem()
                || !(self.getUseItem().getItem() instanceof GreatswordItem)) {
            return;
        }
        // Bug 修复 78：蓄力比例用宿主 ChargeableItem 的蓄力进度（getChargePercentage），
        // 原公式把 useDuration（含 FREEZE）当蓄力时长算，蓄力中比例恒为 0 → 范围圈半径固定不增长。
        GreatswordItem greatsword = (GreatswordItem) self.getUseItem().getItem();
        double fraction = Mth.clamp(greatsword.getChargePercentage(held, self, self.getTicksUsingItem()),
                0.0, 1.0);
        double maxRange = Math.max(MIN_RANGE, MozzarellaConfig.get().sansiGreatswordMaxRange);
        double range = MIN_RANGE + (maxRange - MIN_RANGE) * fraction;

        PoseStack poseStack = ctx.matrixStack();
        poseStack.pushPose();
        // 世界坐标 → 相机空间
        Vec3 cam = ctx.camera().getPosition();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer lines = ctx.consumers().getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Bug 修复 30 + 106 + 129：脚底地面<b>半透明实心圆盘</b>（高度抬到 0.1 防 Z-fight）。
        // 129：同心圆网只有线框、不够醒目；改画真正填满的半透明圆盘——
        // RenderType.debugQuads()（POSITION_COLOR + QUADS + 半透明混合）每个扇区一个 quad：
        // (圆心, 弧上一点, 弧上另一点, 圆心)，四边形退化成三角形，圆面即被填满。
        // Bug 修复 155 + 167：未到可造成伤害（蓄力过半前）整盘显示<b>中性灰</b>（r=g=b，
        // 早前固定蓝通道 0.06/0.08 导致灰里带黄绿）。
        // 1.12.2.24：可造成伤害后不再绿→黄→红渐变，改用<b>小骑士三四职业色</b>
        // （0x2244FF = new Color(34,68,255)，与角色 HUD roleColor 一致）。
        boolean damageReady = fraction >= 0.5f;
        float r;
        float g;
        float fillB;
        float borderB;
        if (!damageReady) {
            r = 0.45f;
            g = 0.45f;
            fillB = 0.45f;
            borderB = 0.45f;
        } else {
            r = 34 / 255f;
            g = 68 / 255f;
            fillB = 1.0f;
            borderB = 1.0f;
        }
        double groundY = self.getY() + 0.10;
        double px = self.getX();
        double pz = self.getZ();

        // 实心盘：48 个扇区，内层(2/3)更浓、外缘略淡，视觉接近"中心实心、边界渐隐"
        VertexConsumer fill = ctx.consumers().getBuffer(RenderType.debugQuads());
        for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
            double a0 = i * Math.PI * 2.0 / CIRCLE_SEGMENTS;
            double a1 = (i + 1) * Math.PI * 2.0 / CIRCLE_SEGMENTS;
            double c0 = Math.cos(a0);
            double s0 = Math.sin(a0);
            double c1 = Math.cos(a1);
            double s1 = Math.sin(a1);
            float alpha = 0.30f + 0.10f * (1f - (float) i / CIRCLE_SEGMENTS); // 均匀即可
            // 内圈半径占满 range，直接整盘填充
            fill.addVertex(mat, (float) px, (float) groundY, (float) pz).setColor(r, g, fillB, alpha);
            fill.addVertex(mat, (float) (px + c0 * range), (float) groundY, (float) (pz + s0 * range))
                    .setColor(r, g, fillB, alpha);
            fill.addVertex(mat, (float) (px + c1 * range), (float) groundY, (float) (pz + s1 * range))
                    .setColor(r, g, fillB, alpha);
            fill.addVertex(mat, (float) px, (float) groundY, (float) pz).setColor(r, g, fillB, alpha);
        }

        // 边框（粗环）：外圈 + 内圈 0.15 双线，环带径向连线加粗观感
        double borderInner = Math.max(0.0, range - 0.15);
        Vec3 prevOuter = null;
        Vec3 prevInner = null;
        for (int i = 0; i <= CIRCLE_SEGMENTS; i++) {
            double angle = i * Math.PI * 2.0 / CIRCLE_SEGMENTS;
            double ca = Math.cos(angle);
            double sa = Math.sin(angle);
            Vec3 pOuter = new Vec3(px + ca * range, groundY, pz + sa * range);
            Vec3 pInner = new Vec3(px + ca * borderInner, groundY, pz + sa * borderInner);
            if (prevOuter != null) {
                line(lines, pose, prevOuter, pOuter, r, g, borderB, 1.0f);
                line(lines, pose, prevInner, pInner, r, g, borderB, 0.6f);
                line(lines, pose, prevOuter, pInner, r, g, borderB, 0.45f); // 环带径向连线
            }
            prevOuter = pOuter;
            prevInner = pInner;
        }

        poseStack.popPose();
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, Vec3 from, Vec3 to,
            float r, float g, float b, float alpha) {
        Matrix4f mat = pose.pose();
        vc.addVertex(mat, (float) from.x, (float) from.y, (float) from.z)
                .setColor(r, g, b, alpha)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
        vc.addVertex(mat, (float) to.x, (float) to.y, (float) to.z)
                .setColor(r, g, b, alpha)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
