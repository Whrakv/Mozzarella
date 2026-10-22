package com.mozzarella.client;

import java.util.List;
import java.util.UUID;

import com.mozzarella.network.MeituanOrderBoardPayload;

import net.minecraft.client.Minecraft;

/**
 * 【接单机】窗口的客户端账本（第 136 项）：服务端推下来的"待接取"整份快照。
 *
 * <p>已接取的订单不在这里——它们由既有的 {@link MeituanClientState}
 * （{@code MeituanOrdersSyncPayload}）维护，窗口两边各读一份。</p>
 *
 * <p>倒计时与 HUD 同一套做法：快照带的是"发送那一刻的剩余秒数"，客户端以收到时的
 * {@code level.getGameTime()} 为基准自行扣减。</p>
 */
public final class MeituanOrderBoardClientState {

    public record PendingOrder(UUID customer, String name, String displayKey, String displayName,
            int price, byte kind, int remainingSeconds) {
    }

    private static List<PendingOrder> pending = List.of();
    private static long receivedAtGameTime;

    private MeituanOrderBoardClientState() {
    }

    public static void accept(MeituanOrderBoardPayload payload) {
        pending = payload.entries().stream()
                .map(e -> new PendingOrder(e.customer(), e.name(), e.displayKey(), e.displayName(),
                        e.price(), e.kind(), e.remainingSeconds()))
                .toList();
        Minecraft client = Minecraft.getInstance();
        receivedAtGameTime = client.level == null ? 0 : client.level.getGameTime();
    }

    public static List<PendingOrder> pending() {
        return pending;
    }

    /** 该笔此刻还剩几秒（收快照那一刻起本地倒数）。 */
    public static int remainingSeconds(PendingOrder order) {
        Minecraft client = Minecraft.getInstance();
        long now = client.level == null ? 0 : client.level.getGameTime();
        long elapsed = Math.max(0, now - receivedAtGameTime) / 20;
        return (int) Math.max(0, order.remainingSeconds() - elapsed);
    }

    public static void clear() {
        pending = List.of();
        receivedAtGameTime = 0;
    }
}
