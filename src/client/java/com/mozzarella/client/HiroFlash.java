package com.mozzarella.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/**
 * 2.8.24：死亡回溯的两种白光。
 *
 * <ul>
 *   <li><b>长按期间（只有希罗本人）</b>：屏幕在长按时长内<b>缓慢变白</b>，白满时正好触发；</li>
 *   <li><b>回溯瞬间（全场）</b>：一次 0.7 秒的快闪。</li>
 * </ul>
 */
public final class HiroFlash {

    private static long flashUntil;
    private static long channelStart;
    private static long channelEnd;

    private HiroFlash() {
    }

    /** 全场快闪。 */
    public static void trigger() {
        flashUntil = System.currentTimeMillis() + 700L;
        channelStart = 0L;
        channelEnd = 0L;
    }

    /** 希罗本人：长按开始，ticks 刻内缓慢变白。 */
    public static void beginChannel(int ticks) {
        long now = System.currentTimeMillis();
        channelStart = now;
        channelEnd = now + Math.max(1, ticks) * 50L;
        flashUntil = 0L;
    }

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            long now = System.currentTimeMillis();
            int alpha = 0;
            if (now < channelEnd) {
                float ratio = (now - channelStart) / (float) (channelEnd - channelStart);
                alpha = (int) (Math.min(1.0F, ratio) * 235.0F);
            } else if (now < flashUntil) {
                alpha = (int) ((flashUntil - now) / 700.0F * 235.0F);
            }
            if (alpha <= 0) {
                return;
            }
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | 0xFFFFFF);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> {
                    flashUntil = 0L;
                    channelStart = 0L;
                    channelEnd = 0L;
                });
    }
}
