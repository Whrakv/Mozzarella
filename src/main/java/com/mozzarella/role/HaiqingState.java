package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 命运少女的<b>每局</b>运行时状态（单机 / 单场对局共用一份）。
 *
 * <p>为避免注册自定义 CCA 世界组件的样板代码，这里用一个随对局重置的静态状态对象承载：
 * 【宿命回响】的标记表、一次性使用记录、【幸运点】各"6"事件的边沿触发标记，以及
 * <b>杀手阵营只剩命运少女自己</b>（{@link HaiqingLuckyPoints} 判定）后无护盾疯魔的解锁位
 * 与所有命运少女<b>共享</b>的冷却时间戳。</p>
 *
 * <p>代价：不持久化到存档（服务器中途重启会丢失当局标记状态）。一局 murder 对局本就不跨重启，
 * 可接受；后续若需要持久化，可升级为 CCA 世界组件。重置时机见 {@link HaiqingLuckyPoints}
 * （检测到对局从"未运行"变为"运行中"时调用 {@link #reset()}）。</p>
 */
public final class HaiqingState {

    /** 单例：一台服务器同一时刻只跑一局 murder。 */
    private static final HaiqingState INSTANCE = new HaiqingState();

    public static HaiqingState get() {
        return INSTANCE;
    }

    private HaiqingState() {
    }

    // ==================== 【宿命回响】标记表 ====================

    /** 一次标记的信息。 */
    public static final class MarkInfo {
        /** 打出此标记的命运少女 UUID（连锁死亡时给她结算金币）。 */
        public final UUID markerUuid;
        /** 距离"被标记者得知自己被标记"还剩多少 tick。 */
        public int revealCountdownTicks;
        /** 是否已通知过被标记者。 */
        public boolean revealed;

        MarkInfo(UUID markerUuid, int revealCountdownTicks) {
            this.markerUuid = markerUuid;
            this.revealCountdownTicks = revealCountdownTicks;
        }
    }

    /** 被标记玩家 UUID → 标记信息。<b>整局共享</b>，互换身份不清空。 */
    private final Map<UUID, MarkInfo> marks = new HashMap<>();

    /**
     * 【宿命回响】可用的标记次数账本：<b>可用 = 1（基础）+ 互换次数 + 商店购买次数 − 已用</b>
     * （2.4.0 起商店也能花 {@code haiqingEchoBuyPrice} 金币买 1 次，与互换走同一个入口
     * {@link #addSwap()}）。所有命运少女共享；每次互换身份 <b>+1</b>（可叠加，不再重置回 1，
     * Bug 命运少女-2），使用标记消耗 1（Bug 命运少女：未互换也保留基础 1 次，开局 HUD 即显示 ×1）。
     */
    private int echoSwaps = 0;
    private int echoUsed = 0;

    // ==================== 【幸运点】/ 疯魔 ====================

    /** 疯魔（主动技能升级为【宿命终结】）是否已解锁——解锁条件是"杀手阵营只剩命运少女自己"。 */
    private boolean frenzyUnlocked = false;
    /** 所有命运少女共享的疯魔冷却结束时的世界游戏刻（{@code level.getGameTime()}）。 */
    private long frenzyCooldownEndGameTime = 0L;

    // 各"6"事件的边沿触发标记，保证每局只触发一次（每个节点给命运少女的随机金币见
    // MozzarellaConfig#haiqingLuckyCoinMin / haiqingLuckyCoinMax，5 的倍数）。
    public boolean luckyTimeGiven = false;       // 剩余 6 分钟 → 命运少女 +随机金币
    public boolean luckyElapsedGiven = false;    // 已进行 6 分钟 → 命运少女 +随机金币
    public boolean luckySixDeadDone = false;     // 死亡 6 人 → 命运少女 +随机金币
    public boolean luckySixAliveDone = false;    // 存活剩 6 人 → 命运少女 +随机金币
    public boolean luckySixTraumaDone = false;   // 仍处于【命运创伤】的存活者 6 人 → 命运少女 +随机金币

    /** 连锁死亡结算中的重入守卫（避免连锁触发连锁导致重复/递归结算）。 */
    public boolean resolvingChainDeath = false;

    // ==================== 访问 / 变更 ====================

    public void mark(UUID target, UUID marker, int revealTicks) {
        marks.put(target, new MarkInfo(marker, revealTicks));
    }

    public boolean isMarked(UUID player) {
        return marks.containsKey(player);
    }

    public MarkInfo getMark(UUID player) {
        return marks.get(player);
    }

    public Map<UUID, MarkInfo> marks() {
        return marks;
    }

    public void removeMark(UUID player) {
        marks.remove(player);
    }

    /** 【宿命回响】剩余可用次数（基础 1 + 互换次数 − 已用）。 */
    public int remainingUses() {
        return Math.max(0, 1 + echoSwaps - echoUsed);
    }

    /** 互换身份：标记次数 +1（可叠加，不清空已用）。 */
    public void addSwap() {
        echoSwaps++;
    }

    /** 使用一次标记；没有可用次数时返回 false。 */
    public boolean consumeUse() {
        if (remainingUses() <= 0) {
            return false;
        }
        echoUsed++;
        return true;
    }

    /** 本局互换过几次（调试/HUD 用）。 */
    public int echoSwaps() {
        return echoSwaps;
    }

    public boolean isFrenzyUnlocked() {
        return frenzyUnlocked;
    }

    public void unlockFrenzy() {
        this.frenzyUnlocked = true;
    }

    public boolean isFrenzyReady(long nowGameTime) {
        return nowGameTime >= frenzyCooldownEndGameTime;
    }

    public long frenzyRemainingTicks(long nowGameTime) {
        return Math.max(0L, frenzyCooldownEndGameTime - nowGameTime);
    }

    public void startFrenzyCooldown(long endGameTime) {
        this.frenzyCooldownEndGameTime = endGameTime;
    }

    /** 对局开始时重置全部状态。 */
    public void reset() {
        marks.clear();
        echoSwaps = 0;
        echoUsed = 0;
        frenzyUnlocked = false;
        frenzyCooldownEndGameTime = 0L;
        luckyTimeGiven = false;
        luckyElapsedGiven = false;
        luckySixDeadDone = false;
        luckySixAliveDone = false;
        luckySixTraumaDone = false;
        resolvingChainDeath = false;
    }
}
