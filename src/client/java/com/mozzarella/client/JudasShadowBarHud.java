package com.mozzarella.client;

import com.mozzarella.role.JudasRole;
import com.mozzarella.role.JudasShadowClientState;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 堕化犹大【遁影】持续时间进度条（Bug 修复 33，72/73 修订）。
 *
 * <p>技能键遁影没有右键蓄力条，客户端本地计时画一条"物品栏上方"的倒计时条。
 * 时长以服务端广播为准（{@code JudasShadowStatePayload} 携带剩余/最大 tick，
 * 见 {@link JudasShadowClientState#shadowRemainingTicks}）：</p>
 * <ul>
 *   <li>穿人加成会顶长服务端时长，广播随之刷新 → 进度条超过基础时长后<b>保持 100%</b>，
 *       仅剩余秒数继续更新（Bug 修复 72）；</li>
 *   <li>加成让剩余回涨 → 条不会再"提前归零消失、人却还在影子里"（Bug 修复 73）。</li>
 * </ul>
 */
public final class JudasShadowBarHud {

    private JudasShadowBarHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(JudasRole.ID, JudasShadowBarHud::render);
    }

    private static void render(FakeGuiGraphics context, DeltaTracker tickCounter) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) {
            return;
        }
        var uuid = mc.player.getUUID();
        if (!JudasShadowClientState.isInShadow(uuid)) {
            return;
        }
        int remaining = JudasShadowClientState.shadowRemainingTicks(uuid, mc.level.getGameTime());
        int maxTicks = JudasShadowClientState.shadowMaxTicks(uuid);
        if (remaining <= 0 || maxTicks <= 0) {
            return; // 已到点（服务端即将强制收尾）或广播尚未到达
        }

        int barWidth = 90;
        int x = context.guiWidth() / 2 - barWidth / 2;
        int y = context.guiHeight() - 33; // 物品栏（快捷栏）上方
        int height = 4;
        // 底
        context.fill(x - 1, y - 1, x + barWidth + 1, y + height + 1, 0xAA000000);
        // 进度：由紫向暗红（时长越少越红）。穿人加成后剩余可能超过基础最大时长 → 钳到满条。
        double fraction = Math.min(1.0, (double) remaining / maxTicks);
        int fill = (int) (barWidth * fraction);
        int color = 0xFF000000 | (int) (0x88 + 0x77 * (1.0 - fraction)) << 16
                | 0x22 << 8 | (int) (0xEE * fraction);
        context.fill(x, y, x + fill, y + height, color);
        // 剩余秒数文本（右侧）：按权威剩余算，带 1 位小数（Bug 修复 170）
        Component text = Component.literal(
                String.format(java.util.Locale.ROOT, "%.1fs", remaining / 20.0));
        context.drawString(mc.font, text, x + barWidth + 6, y - 1, 0xFFFFFF);
    }
}
