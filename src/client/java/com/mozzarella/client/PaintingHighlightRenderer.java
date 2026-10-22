package com.mozzarella.client;

import com.mozzarella.minigame.PaintingQuest;

import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * 画板的**任务点直觉透视**（第 210 项，用户 10/1）。
 *
 * <h3>为什么不能借宿主那条链</h3>
 * <p>宿主的任务点透视是"服务端扫描（只认实现了 {@code TaskInstinctShowableInterface} 的方块）→
 * 下发坐标 → 客户端按当前任务匹配的类型画穿墙线框"。画板是方块小镇的普通方块，两边都不认它，
 * 所以坐标与类型都得我们自己来。</p>
 *
 * <h3>做法（不需要任何 mixin）</h3>
 * <ul>
 *   <li>坐标：{@link PaintingEaselClientState}（服务端下发）；</li>
 *   <li>类型：在宿主自带的"任务高亮设置"界面里注册一项 {@code task.mozzarella.painting}
 *       （{@code TaskInstinctManager#registerTaskInstinctType}），于是玩家能单独开关它；</li>
 *   <li>渲染：复用宿主 <b>public</b> 的 {@code TaskBlockOverlayRenderer#renderBlockOverlay}
 *       + {@code flushLines}（它内部关深度测试，就是"穿墙"），挂在 {@code AFTER_TRANSLUCENT}；</li>
 *   <li>门控（用户口径"在需要时"）：<b>开着任务点透视</b> + 该类型没被玩家关掉
 *       + <b>手上确实有绘画任务</b>。</li>
 * </ul>
 */
public final class PaintingHighlightRenderer {

    /** 我们占用的任务点类型号（宿主已用到 1~25，取 30 这个空位）。 */
    private static final int TYPE = 30;

    private PaintingHighlightRenderer() {
    }

    /** 客户端初始化时调一次：注册类型 + 挂渲染回调。 */
    public static void register() {
        try {
            io.wifi.starrailexpress.client.util.TaskInstinctManager.registerTaskInstinctType(
                    TYPE, Component.translatable("task.mozzarella.painting"), true);
        } catch (Throwable t) {
            // 宿主没这个 API / 类型号被占：只影响"能不能单独开关"，透视本身照旧
            com.mozzarella.MozzarellaMod.LOGGER.debug("Painting quest: task instinct type not registered", t);
        }
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(
                PaintingHighlightRenderer::render);
    }

    private static void render(
            net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context) {
        if (!shouldShow()) {
            return;
        }
        java.util.List<BlockPos> easels = PaintingEaselClientState.easels();
        if (easels.isEmpty()) {
            return;
        }
        java.awt.Color color = new java.awt.Color(PaintingQuest.HIGHLIGHT_COLOR);
        for (BlockPos pos : easels) {
            org.agmas.noellesroles.client.TaskBlockOverlayRenderer.renderBlockOverlay(
                    context, pos, color, 1.0f, true, 0.0f);
        }
        // 宿主自己的那一趟已经在 AFTER_TRANSLUCENT 里 flush 过；我们后注册、后执行，所以自己收尾
        org.agmas.noellesroles.client.TaskBlockOverlayRenderer.flushLines();
    }

    /** "在需要时"：开了任务透视 + 类型没被关掉 + （旁观/创造，或手上有绘画任务）。 */
    private static boolean shouldShow() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return false;
        }
        if (!org.agmas.noellesroles.client.NoellesrolesClient.isTaskInstinctEnabled) {
            return false;
        }
        try {
            if (!io.wifi.starrailexpress.client.util.TaskInstinctManager
                    .isTaskInstinctTypeShowable(TYPE)) {
                return false;
            }
        } catch (Throwable ignored) {
            // 拿不到筛选状态就当"显示"
        }
        // 第 221 项（用户 10/1）：旁观者/创造模式下，宿主自己的任务点透视是"全开"的
        // （TaskBlockOverlayRenderer 里对这两种身份 shouldDisplay 恒真），
        // 画板也跟着一起看得见；存活玩家仍然只在"手上有绘画任务"时才看得见（沿用 210 的口径）。
        if (isSpectatingOrCreative()) {
            return true;
        }
        return hasPaintingTask(mc.player);
    }

    /** 与宿主同口径：旁观者 / 创造模式（以及它们对应的"死亡后未复活"状态）。 */
    private static boolean isSpectatingOrCreative() {
        try {
            return io.wifi.starrailexpress.client.SREClient.isPlayerSpectatingOrCreative();
        } catch (Throwable ignored) {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && (mc.player.isSpectator() || mc.player.isCreative());
        }
    }

    /** 这名玩家手上有没有我们这条绘画任务（客户端读的是同步过来的那份任务表）。 */
    public static boolean hasPaintingTask(Player player) {
        SREPlayerTaskComponent comp = SREPlayerTaskComponent.KEY.get(player);
        if (comp == null) {
            return false;
        }
        SREPlayerTaskComponent.TrainTask task = comp.tasks.get(SREPlayerTaskComponent.Task.CUSTOM);
        return task != null && PaintingQuest.ID.equals(task.getCustomTaskId());
    }
}
