package com.mozzarella.client;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.HiroDejaVuData;
import com.mozzarella.role.NikaidoHiroRole;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 二阶堂希罗的右下角 HUD（1.14.0.0-alpha.34 第 129 项定稿）。
 *
 * <p>固定第一行是概览：<code>【死亡回溯·既视感】剩余 X 秒</code>；
 * 之后按判定等级（{@code hiroDejaVuMode}）换内容：</p>
 * <ul>
 *   <li><b>宽容</b>：<code>内心状态：放松/无/紧张/不安</code>（这一档没有"放松"）；
 *       若开了 {@code hiroDejaVuShowCooldown}，再补两行
 *       <code>【既视感·提醒/警告】就绪 / 冷却中 X.Xs</code>。</li>
 *   <li><b>标准</b>：<code>内心状态：…</code>，其中"放松"后面带恢复进度 {@code 0/Xs}。</li>
 *   <li><b>严苛</b>：不显示内心状态，恒为一行 <code>【既视感】就绪 / 已触发</code>
 *       （第 227 项：不再补内心状态那一行）。</li>
 * </ul>
 *
 * <p>窗口结束后整块清空（一个字都不留）；文字用希罗的职业色。</p>
 */
public final class HiroDejaVuHud {

    private static final int LINE_H = 11;

    /** 第 153 项（用户 9/30）：与宿主技能栏的"就绪 / 冷却中"同一套配色。 */
    private static final int CD_READY_COLOR = 0xFF72C17B;
    private static final int CD_ACTIVE_COLOR = 0xFF5EB7D8;
    /** 第 145 项："生效中"用第三种颜色（橙），与就绪/冷却都区分得开。 */
    private static final int CD_ACTIVE_NOW_COLOR = 0xFFFFA53C;

    /** 第 152 项：四种内心状态各自的标准色。第 202 项（用户 10/1）：放松改 aqua、无改 white。 */
    private static final int MOOD_RELAX_COLOR = 0xFF55FFFF;
    private static final int MOOD_NONE_COLOR = 0xFFFFFFFF;
    private static final int MOOD_TENSE_COLOR = 0xFFFF5555;
    private static final int MOOD_UNEASY_COLOR = 0xFFAA0000;

    private HiroDejaVuHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(NikaidoHiroRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || SREClient.gameComponent == null) {
                return;
            }
            if (!SREClient.gameComponent.isRunning()
                    || !GameUtils.isPlayerAliveAndSurvival(client.player)) {
                return;
            }
            HiroDejaVuData data = HiroDejaVuData.of(client.player);
            if (data == null || !data.windowOpen()) {
                return; // 窗口结束后整块清空
            }

            MozzarellaConfig cfg = MozzarellaConfig.get();
            int mode = Math.max(0, Math.min(2, cfg.hiroDejaVuMode));
            var font = client.font;
            int color = NikaidoHiroRole.COLOR;
            // 第 144 项（用户 9/30）：「已触发」两行用标准红，而不是职业色
            int triggeredColor = 0xFFFF5555;
            int x = context.guiWidth() - 10;
            int y = context.guiHeight() - LINE_H - 10;

            // 从下往上画，最后一行在最下面。
            // 第 202 项（用户 10/1）改版：
            //  · 通用：去掉最上面那行"【死亡回溯·既视感】剩余 X 秒"；内心状态保留；
            //  · 宽容(0)：一行三态（就绪 / 冷却中 X秒 / 生效中），名字用职业色、状态用它自己的颜色；
            //  · 严苛(2)：一行"就绪 / 已触发"（替代原先那两行"已触发"，也替代倒计时）；
            //    第 227 项（用户 10/1）：严苛档恒为一行，不再补内心状态那一行。
            if (mode == 2) {
                if (data.triggeredNormal) {
                    // 第 227 项（用户 10/1）：严苛档恒为一行，别画成"【既视感】【既视感】已触发"。
                    // 第 259 项（用户 10/2）：这一行改成与宽容档同一种画法——**名字用职业色、
                    // 状态用标准红**（原来是整行一个红色）。所以不再用那条自带名字的
                    // `line_triggered`（"%s已触发"），改用只有状态文字的 `state_triggered`。
                    y = drawRightPair(context, font,
                            Component.translatable("hud.mozzarella.nikaido_hiro.deja_vu_name"),
                            Component.translatable("hud.mozzarella.nikaido_hiro.state_triggered"),
                            x, y, color, triggeredColor);
                } else {
                    y = drawRightPair(context, font,
                            Component.translatable("hud.mozzarella.nikaido_hiro.deja_vu_name"),
                            Component.translatable("hud.mozzarella.nikaido_hiro.cd_ready"),
                            x, y, color, CD_READY_COLOR);
                }
            } else {
                if (mode == 0 && cfg.hiroDejaVuShowCooldown) {
                    Component state;
                    int stateColor;
                    if (data.phase != HiroDejaVuData.PHASE_NONE) {
                        state = Component.translatable("hud.mozzarella.nikaido_hiro.cd_active_now");
                        stateColor = CD_ACTIVE_NOW_COLOR;
                    } else if (data.dejaVuCooldown > 0) {
                        state = Component.translatable("hud.mozzarella.nikaido_hiro.cd_active",
                                String.format("%.1f", data.dejaVuCooldown / 20.0f));
                        stateColor = CD_ACTIVE_COLOR;
                    } else {
                        state = Component.translatable("hud.mozzarella.nikaido_hiro.cd_ready");
                        stateColor = CD_READY_COLOR;
                    }
                    y = drawRightPair(context, font,
                            Component.translatable("hud.mozzarella.nikaido_hiro.deja_vu_name"), state,
                            x, y, color, stateColor);
                }
                // 内心状态按状态分色（标签仍用职业色，只把"值"那一段染色）。
                y = drawRightPair(context, font,
                        Component.translatable("hud.mozzarella.nikaido_hiro.mood_label"),
                        moodValue(data), x, y, color, moodColor(data));
            }
            // 第 202 项：最上面那行"剩余时间"已按要求去除（原本还有 drawRight(deja_vu) 那一次调用）。
        });
    }

    /** 内心状态那一段的"值"（标签由 {@code mood_label} 单独给）。 */
    private static Component moodValue(HiroDejaVuData data) {
        return switch (data.mood) {
            case HiroDejaVuData.MOOD_RELAX -> Component.translatable(
                    "hud.mozzarella.nikaido_hiro.mood_relax_progress",
                    // 第 258 项（用户 2026/10/2）：原来这里传的是 `crowdTicks / 20` 的**整数除法**，
                    // 计数器从 0 一路到 9 之后就整段结束（进度到 200 刻时被动恢复、这一行直接消失），
                    // 看起来像"9/10 处直接跳到结束"。改成保留一位小数：0.0 → 0.5 → … → 9.5，
                    // 判定阈值（hiroDejaVuResetSeconds）一点没动，只是把进度显示得连续。
                    String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, data.crowdTicks) / 20.0f),
                    Math.max(1, MozzarellaConfig.get().hiroDejaVuResetSeconds));
            case HiroDejaVuData.MOOD_TENSE -> Component.translatable("hud.mozzarella.nikaido_hiro.mood_tense");
            case HiroDejaVuData.MOOD_UNEASY -> Component.translatable("hud.mozzarella.nikaido_hiro.mood_uneasy");
            default -> Component.translatable("hud.mozzarella.nikaido_hiro.mood_none");
        };
    }

    /** 第 152 项：内心状态那一行的"值"用什么颜色。 */
    private static int moodColor(HiroDejaVuData data) {
        return switch (data.mood) {
            case HiroDejaVuData.MOOD_RELAX -> MOOD_RELAX_COLOR;
            case HiroDejaVuData.MOOD_TENSE -> MOOD_TENSE_COLOR;
            case HiroDejaVuData.MOOD_UNEASY -> MOOD_UNEASY_COLOR;
            default -> MOOD_NONE_COLOR;
        };
    }

    /**
     * 第 202 项（用户 10/1）：宽容档那一行改成"名字（职业色）+ 状态（状态色）"两段，
     * 所以原来整行一个颜色的 {@code cooldownLine} 与 {@code cd_line} 键一并删除，
     * 状态文本在 {@code register()} 里就地拼。
     *
     * <p>第 259 项（用户 10/2）：严苛档的"已触发"也改成同样的两段画法，
     * 于是原先那条只给单段用的 {@code drawRight(...)} 没有调用点了，一并删掉。</p>
     */

    /** 同一行画"标签 + 值"，两段各自上色（第 152 项）。 */
    private static int drawRightPair(io.wifi.utils.client.betterrender.FakeGuiGraphics context,
            net.minecraft.client.gui.Font font, Component label, Component value, int rightX, int y,
            int labelColor, int valueColor) {
        int labelWidth = font.width(label);
        int startX = rightX - labelWidth - font.width(value);
        context.drawString(font, label, startX, y, labelColor, true);
        context.drawString(font, value, startX + labelWidth, y, valueColor, true);
        return y - LINE_H;
    }
}
