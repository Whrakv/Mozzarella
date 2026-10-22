package com.mozzarella.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** 独立于原版动作栏；职业自己的动作栏消息不会覆盖保护提示。 */
public final class PigBoRestrictedHud {
    private static final long DISPLAY_MS = 2400;
    private static final Component MESSAGE = Component.translatable("message.mozzarella.pig_bo.restricted");
    private static long visibleUntil;

    private PigBoRestrictedHud() {}

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui || System.currentTimeMillis() >= visibleUntil) return;
            int width = mc.font.width(MESSAGE);
            int x = (graphics.guiWidth() - width) / 2;
            int y = graphics.guiHeight() - 94;
            graphics.fill(x - 5, y - 3, x + width + 5, y + mc.font.lineHeight + 3, 0xA0000000);
            graphics.drawString(mc.font, MESSAGE, x, y, 0xFFFFD966, true);
        });
    }

    public static void show() {
        visibleUntil = System.currentTimeMillis() + DISPLAY_MS;
    }

    public static void clear() {
        visibleUntil = 0;
    }
}
