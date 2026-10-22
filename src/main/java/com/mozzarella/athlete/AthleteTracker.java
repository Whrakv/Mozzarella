package com.mozzarella.athlete;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运动员饮食事件的跨 mixin 传递。
 *
 * <p>{@code AthleteItemMixin}（注入 {@code LivingEntity.completeUsingItem}）检测到运动员喝雪碧/吃巧乐兹时，
 * 把玩家 UUID 写入这里；{@code AthleteSprintMixin}（运动员组件 tick）轮询消费，以此判定"雪人四项"进度与
 * 饮食触发的心跳。用 per-player 集合避免多名运动员之间的竞态。</p>
 */
public final class AthleteTracker {

    public static final Set<UUID> pendingSprite = ConcurrentHashMap.newKeySet();
    public static final Set<UUID> pendingQiaolezi = ConcurrentHashMap.newKeySet();

    private AthleteTracker() {
    }
}
