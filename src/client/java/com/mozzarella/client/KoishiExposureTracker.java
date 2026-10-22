package com.mozzarella.client;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 古明地恋客户端暴露追踪——服务端通过 {@code ExposureSyncPayload} 通知，本地维护
 * "(恋恋, 观察者) → 观察者是否已暴露给这具恋恋"的集合（Bug 修复 42：按恋恋维度区分，
 * 识破一个恋恋不再让所有恋恋一起被看见），供渲染 mixin 与直觉高亮查询。
 */
public final class KoishiExposureTracker {

    /**
     * 恋恋 → 已识破她的观察者集合。
     *
     * <p>1.13.2.24：原来是 {@code Set<ExposedKey>}，查询要现建一个 {@code ExposedKey}——
     * 而 {@link #isExposed} 被两条渲染 mixin 在<b>每帧每实体</b>的路径上调用（
     * {@code KoishiRenderDistanceMixin}、{@code KoishiShadowMixin}），纯查询却在疯狂分配。
     * 改成嵌套表后查询只走两次哈希查找，零分配。</p>
     */
    private static final Map<UUID, Set<UUID>> EXPOSED = new ConcurrentHashMap<>();

    private KoishiExposureTracker() {
    }

    public static void markExposed(UUID koishi, UUID observer) {
        EXPOSED.computeIfAbsent(koishi, k -> ConcurrentHashMap.newKeySet()).add(observer);
    }

    public static void markUnexposed(UUID koishi, UUID observer) {
        Set<UUID> observers = EXPOSED.get(koishi);
        if (observers != null) {
            observers.remove(observer);
            if (observers.isEmpty()) {
                EXPOSED.remove(koishi, observers);
            }
        }
    }

    /** 该观察者是否已暴露给这具恋恋。 */
    public static boolean isExposed(UUID koishi, UUID observer) {
        Set<UUID> observers = EXPOSED.get(koishi);
        return observers != null && observers.contains(observer);
    }

    public static void clear() {
        EXPOSED.clear();
    }
}
