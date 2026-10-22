package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 各客户端本地记录"谁正在遁影、谁带着长子名分"，由服务端的 {@code JudasShadowStatePayload} 广播维护。
 *
 * <p>放在 {@code com.mozzarella.role} 而不是 mixin 包：mixins.json 声明的包禁止被普通类引用
 * （见 {@code DraftSheriffRefill*Mixin} 的注释，那次踩过一次运行时 IllegalClassLoadError）。
 * 模型隐藏、爬行姿势、移动速度、影子渲染都读这里。</p>
 *
 * <p>服务端不会用到本类——它自己有权威状态。</p>
 */
public final class JudasShadowClientState {

    /** 遁影中的人 → 是否持有长子名分（影响影子大小）。 */
    private static final Map<UUID, Boolean> inShadow = new HashMap<>();

    /** 遁影中的人 → 进入遁影时的客户端游戏刻（Bug 修复 33：遁影持续时间进度条用）。 */
    private static final Map<UUID, Long> shadowStartAt = new HashMap<>();

    /**
     * 遁影中的人 → 服务端广播的剩余时长（tick）。见 {@code JudasShadowStatePayload} 的说明：
     * 客户端在两次广播之间按收到时刻线性递减，穿人加成会带来新一轮广播把剩余顶回去。
     */
    private static final Map<UUID, Integer> shadowRemaining = new HashMap<>();

    /** 遁影中的人 → 服务端广播的最大时长（tick）。 */
    private static final Map<UUID, Integer> shadowMaxTicks = new HashMap<>();

    /**
     * 服务端「主动顶起 usingItem flag」的镜像（Bug 183）：技能键遁影的假举刀是服务端
     * {@code startUsingItem} 置的 entity flag 同步到本地后才有的，与玩家自己按右键无关——
     * 客户端一旦发现「本地 startUsingItem 不是由按右键驱动的」，就记一笔。详见
     * {@code JudasShadowToggleHoldMixin}：第一人称举刀姿态只该被技能键假举刀之外的东西打断，
     * 右键蓄力模式照常松手收尾。
     */
    private static final Map<UUID, Boolean> toggleHold = new HashMap<>();

    /** 玩家 → 身上的暗影标记层数。只有犹大的客户端会收到这份数据。 */
    private static final Map<UUID, Integer> marks = new HashMap<>();

    /** 某人身上的暗影标记层数。 */
    public static int marksOn(UUID uuid) {
        return marks.getOrDefault(uuid, 0);
    }

    public static void setMarks(UUID uuid, int count) {
        if (count <= 0) {
            marks.remove(uuid);
        } else {
            marks.put(uuid, count);
        }
    }

    private JudasShadowClientState() {
    }

    public static boolean isInShadow(UUID uuid) {
        return inShadow.containsKey(uuid);
    }

    /** 该人是否带着【长子名分】——影子要画得更大。 */
    public static boolean hasBirthright(UUID uuid) {
        return Boolean.TRUE.equals(inShadow.get(uuid));
    }

    public static void set(UUID uuid, boolean active, boolean birthright) {
        set(uuid, active, birthright, 0, 0, 0L);
    }

    /** Bug 修复 33：带进入时刻的版本（客户端游戏刻），供遁影持续时间进度条计时。 */
    public static void set(UUID uuid, boolean active, boolean birthright, long gameTime) {
        set(uuid, active, birthright, 0, 0, gameTime);
    }

    /**
     * Bug 修复 72/73：带服务端权威时长（剩余/最大 tick）的版本。active 时 remaining/maxTicks 为
     * 广播时刻的权威值；进入/退出/穿人加成都会广播，客户端据此推算，不再自算基础时长。
     */
    public static void set(UUID uuid, boolean active, boolean birthright,
            int remainingTicks, int maxTicks, long gameTime) {
        if (active) {
            inShadow.put(uuid, birthright);
            shadowStartAt.put(uuid, gameTime);
            shadowRemaining.put(uuid, Math.max(0, remainingTicks));
            shadowMaxTicks.put(uuid, Math.max(0, maxTicks));
        } else {
            inShadow.remove(uuid);
            shadowStartAt.remove(uuid);
            shadowRemaining.remove(uuid);
            shadowMaxTicks.remove(uuid);
            // Bug 183：遁影结束广播一到，假举刀镜像一并作废（服务端已 stopUsingItem）。
            toggleHold.remove(uuid);
        }
    }

    /** 该人进入遁影的客户端游戏刻（不在遁影中返回 0）。 */
    public static long shadowStartGameTime(UUID uuid) {
        return shadowStartAt.getOrDefault(uuid, 0L);
    }

    /** 该人此刻（客户端游戏刻 now）的剩余时长；不在遁影中返回 0。 */
    public static int shadowRemainingTicks(UUID uuid, long now) {
        Long at = shadowStartAt.get(uuid);
        Integer remaining = shadowRemaining.get(uuid);
        if (at == null || remaining == null) {
            return 0;
        }
        return Math.max(0, remaining - (int) (now - at));
    }

    /**
     * 该人的「服务端假举刀镜像」是否在案（Bug 183）。只对本地玩家有意义：
     * 在案时客户端要把第一人称举刀状态稳住，不被「没按住右键」的本地松手逻辑清掉。
     */
    public static boolean isToggleHold(UUID uuid) {
        return toggleHold.containsKey(uuid);
    }

    /** 记录/清除该人的假举刀镜像。清除入口：遁影结束广播、flag 回落、断线清表。 */
    public static void setToggleHold(UUID uuid, boolean on) {
        if (on) {
            toggleHold.put(uuid, Boolean.TRUE);
        } else {
            toggleHold.remove(uuid);
        }
    }

    /** 该人的最大时长；不在遁影中返回 0。 */
    public static int shadowMaxTicks(UUID uuid) {
        return shadowMaxTicks.getOrDefault(uuid, 0);
    }

    public static Set<UUID> all() {
        return inShadow.keySet();
    }

    public static void clear() {
        inShadow.clear();
        marks.clear();
        toggleHold.clear();
    }
}
