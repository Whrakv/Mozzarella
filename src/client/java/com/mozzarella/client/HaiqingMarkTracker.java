package com.mozzarella.client;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端侧【宿命回响】标记集合（由 {@code HaiqingMarkPayload} 同步）。
 * 只有命运少女的直觉着色会读取它（#A0CBF5 特殊光辉），对其他职业不产生任何可见效果。
 * 局结束 / 新局开始时清空（{@code MozzarellaClient}）。
 */
public final class HaiqingMarkTracker {

    private static final Set<UUID> MARKED = ConcurrentHashMap.newKeySet();

    private HaiqingMarkTracker() {
    }

    public static void set(UUID player, boolean marked) {
        if (marked) {
            MARKED.add(player);
        } else {
            MARKED.remove(player);
        }
    }

    public static boolean isMarked(UUID player) {
        return MARKED.contains(player);
    }

    public static void clear() {
        MARKED.clear();
    }
}
