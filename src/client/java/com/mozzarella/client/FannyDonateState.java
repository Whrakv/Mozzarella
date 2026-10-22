package com.mozzarella.client;

import java.util.UUID;

import com.mozzarella.network.FannyDonateStatePayload;

import org.jetbrains.annotations.Nullable;

/**
 * 古怪神探背包界面用的那一点客户端状态：现在选中谁、每次转多少、觉醒进度。
 *
 * <p>整份由服务端的 {@link FannyDonateStatePayload} 维护——<b>客户端不自己改</b>。
 * 点头像只是往服务端提议，回执到了才换高亮，免得出现"界面上选中了、服务端却没认"的分歧。</p>
 *
 * <p>背包界面每次打开都会新建一个扩展实例（宿主 {@code RoleInventoryScreenExtension} 的约定），
 * 所以这份状态必须是 {@code static}，否则一关背包就没了。</p>
 */
public final class FannyDonateState {

    @Nullable
    private static UUID target;

    private static int amount;
    private static int donated;
    private static int threshold;

    private FannyDonateState() {
    }

    public static void accept(FannyDonateStatePayload payload) {
        target = payload.target();
        amount = payload.amount();
        donated = payload.donated();
        threshold = payload.threshold();
    }

    public static void reset() {
        target = null;
        amount = 0;
        donated = 0;
        threshold = 0;
    }

    @Nullable
    public static UUID target() {
        return target;
    }

    public static boolean isTarget(UUID uuid) {
        return target != null && target.equals(uuid);
    }

    public static int amount() {
        return amount;
    }

    public static int donated() {
        return donated;
    }

    public static int threshold() {
        return threshold;
    }

    /** 已经攒够门槛了没有。门槛为 0 视作一开局就觉醒（与服务端 {@code isAwakened} 一致）。 */
    public static boolean awakened() {
        return donated >= threshold;
    }
}
