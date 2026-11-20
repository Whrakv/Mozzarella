package com.mozzarella.client.sherii;

/** 客户端侧橘雪莉的力度缓存（由 {@code SheriiModePayload} 写入）。 */
public final class SheriiClientState {

    private static int mode;

    private SheriiClientState() {
    }

    public static void update(int newMode) {
        mode = newMode;
    }

    public static int mode() {
        return mode;
    }

    public static void clear() {
        mode = 0;
    }
}
