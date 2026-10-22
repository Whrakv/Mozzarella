package com.mozzarella.client;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.network.HaiqingTransferStatePayload;

import org.jetbrains.annotations.Nullable;

/**
 * 命运少女背包界面用的那一点客户端状态：现在选中谁、每次转多少、补发【命运的指引】的进度，
 * 以及<b>可转账目标名单</b>（背包界面里摆哪些头像全看它）。
 *
 * <p>整份由服务端的 {@link HaiqingTransferStatePayload} 维护——<b>客户端不自己改</b>。
 * 点头像只是往服务端提议，回执到了才换高亮，免得出现"界面上选中了、服务端却没认"的分歧。</p>
 *
 * <p>名单为什么不自己算：阵营（{@code isKillerTeam}）只有服务端有全貌，客户端手上只有玩家列表，
 * 猜出来的名单会多列或漏列。名单以下发那一刻为准，服务端每 20 tick 兜一次变化（详见
 * {@code HaiqingTransfer}）。</p>
 *
 * <p>背包界面每次打开都会新建一个扩展实例（宿主 {@code RoleInventoryScreenExtension} 的约定），
 * 所以这份状态必须是 {@code static}，否则一关背包就没了。</p>
 */
public final class HaiqingTransferState {

    @Nullable
    private static UUID target;

    private static int amount;
    private static int transferred;
    private static int threshold;

    /** 可转账目标名单（服务端下发；空 = 场上暂时没有能收钱的杀手阵营玩家）。 */
    private static final Set<UUID> ELIGIBLE = new HashSet<>();

    private HaiqingTransferState() {
    }

    public static void accept(HaiqingTransferStatePayload payload) {
        target = payload.target();
        amount = payload.amount();
        transferred = payload.transferred();
        threshold = payload.threshold();
        ELIGIBLE.clear();
        ELIGIBLE.addAll(payload.eligible());
    }

    public static void reset() {
        target = null;
        amount = 0;
        transferred = 0;
        threshold = 0;
        ELIGIBLE.clear();
    }

    @Nullable
    public static UUID target() {
        return target;
    }

    public static boolean isTarget(UUID uuid) {
        return target != null && target.equals(uuid);
    }

    /** 该玩家是否在可转账名单里（不在名单里的人连头像都不摆）。 */
    public static boolean isEligible(UUID uuid) {
        return ELIGIBLE.contains(uuid);
    }

    /** 名单是否为空（没有人能收钱：界面照常打开，只给一句提示）。 */
    public static boolean hasNoEligible() {
        return ELIGIBLE.isEmpty();
    }

    public static int amount() {
        return amount;
    }

    public static int transferred() {
        return transferred;
    }

    public static int threshold() {
        return threshold;
    }
}
