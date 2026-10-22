package com.mozzarella.client;

import java.util.UUID;

import com.mozzarella.network.FakerSkinStatePayload;

import org.jetbrains.annotations.Nullable;

/**
 * 伪造家背包界面用的那一点客户端状态：下一具假人顶谁的脸。
 *
 * <p>整份由服务端的 {@link FakerSkinStatePayload} 维护，客户端不自己改
 * （理由与 {@link FannyDonateState} 相同）。背包界面每次打开都会新建扩展实例，
 * 所以这份状态必须是 {@code static}。</p>
 */
public final class FakerSkinState {

    @Nullable
    private static UUID target;

    private FakerSkinState() {
    }

    public static void accept(FakerSkinStatePayload payload) {
        target = payload.target();
    }

    public static void reset() {
        target = null;
    }

    @Nullable
    public static UUID target() {
        return target;
    }

    public static boolean isTarget(UUID uuid) {
        return target != null && target.equals(uuid);
    }
}
