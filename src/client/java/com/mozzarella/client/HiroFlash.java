package com.mozzarella.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;

/**
 * 2.8.23：死亡回溯触发时的全屏白光（0.7 秒淡出）。
 *
 * <p>服务端广播 {@code HiroFlashPayload}，收到后这里把屏幕整体盖成白色并逐帧降低透明度。</p>
 */
public final class HiroFlash {

    private static long until;

    private HiroFlash() {
    }

    public static void trigger() {
        until = System.currentTimeMillis() + 700L;
    }

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            long now = System.currentTimeMillis();
            if (now >= until) {
                return;
            }
            float ratio = (until - now) / 700.0F;
            int alpha = Math.min(255, (int) (ratio * 230.0F)) << 24;
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha | 0xFFFFFF);
        });
        // 退出世界时清掉，避免下次进游戏闪一下
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> until = 0L);
        if (Minecraft.getInstance() == null) {
            until = 0L;
        }
    }
}
