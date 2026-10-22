package com.mozzarella.client;

import com.mozzarella.role.FogShadow2Role;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 雾影·改右下角 HUD（Bug 修复 146 + 161）：<b>两行</b>——恐惧累计 / 蔓延剩余次数。
 *
 * <p>显形中的剩余秒数不再占 HUD 行，改由服务端在显形期间每 tick 走快捷栏标题提示
 * （161，{@code hud.mozzarella.fog2.manifest_actionbar}）；右下角只显示
 * 恐惧累计与蔓延剩余两行，位置较 146 原版略微下调。数据由服务端
 * {@code FogShadow2HudPayload} 每 10 tick 单发（宿主技能面板锚定
 * guiHeight()-panelH-20、底部留 20px，伪造家 HUD 也在这条位线上，错开一行）。</p>
 */
public final class FogShadow2Hud {

    private static int fear;
    private static int winThreshold = 1;
    private static int spreadLeft;
    private static boolean manifesting;

    private FogShadow2Hud() {
    }

    public static void accept(int fear, int winThreshold, int spreadLeft, boolean manifesting) {
        FogShadow2Hud.fear = fear;
        FogShadow2Hud.winThreshold = Math.max(1, winThreshold);
        FogShadow2Hud.spreadLeft = spreadLeft;
        FogShadow2Hud.manifesting = manifesting;
    }

    public static void reset() {
        fear = 0;
        winThreshold = 1;
        spreadLeft = 0;
        manifesting = false;
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(FogShadow2Role.ID, FogShadow2Hud::render);
    }

    private static void render(FakeGuiGraphics context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.player.isSpectator()
                || client.player.isCreative()) {
            return;
        }
        var font = client.font;
        int right = context.guiWidth() - 10;
        int bottom = context.guiHeight() - 6; // Bug 修复 161：两行整体略微下调

        // 第一行：恐惧累计（fear / winThreshold）；第二行：蔓延剩余次数。
        // Bug 修复 161：显形中不再占第三行——剩余秒数改走快捷栏标题（服务端每 tick 发）。
        Component line1 = Component.translatable("hud.mozzarella.fog2.fear_right", fear, winThreshold);
        Component line2 = Component.translatable("hud.mozzarella.fog2.spread_right", spreadLeft);

        int y2 = bottom - font.lineHeight;
        context.drawString(font, line2, right - font.width(line2), y2, 0xFFD4AF37);
        context.drawString(font, line1, right - font.width(line1), y2 - font.lineHeight - 2, 0xFFB0C4DE);
    }
}
