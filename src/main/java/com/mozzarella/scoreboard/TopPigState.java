package com.mozzarella.scoreboard;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 第 238 项（用户 2026/10/1）：当前"每月小脑榜"的<b>榜首玩家们</b>（含并列）。
 *
 * <p>这一个值要同时被两侧读到，所以单独放一个纯状态类（主源码集，客户端也能用）：</p>
 * <ul>
 *   <li><b>服务端</b>：{@link PigLeaderboard} 每 20 tick 重算一次后写进这里；</li>
 *   <li><b>客户端</b>：由 {@code PlayerIdSyncPayload} 带过来（{@code PlayerIdClientCache} 写入），
 *       供显示层把榜首的前缀强制换成 {@code [最🐷之人]}。</li>
 * </ul>
 *
 * <p>ID 外观的读取入口（服务端 {@code PlayerIdAppearance#of} 与客户端 {@code PlayerIdClientCache#of}）
 * 都会查这里，于是 Tab / 记分板 / 名牌 / 准星 / 聊天发送者这五处<b>自动一致</b>。</p>
 *
 * <p>⚠️ <b>2026/10/3 事故与现在的规矩</b>：这里曾经和 {@link PigLeaderboard} 里的一个私有字段
 * <b>各存一份</b>，结果"退到主菜单再进世界"时客户端把这一份清成 {@code null}、那一份还留着原值，
 * 而重算逻辑因为"值没变"直接跳过，两边<b>永远</b>对不上——榜首的强制前缀消失（露出他自己设的
 * 2 个乱码字符），榜首死亡的猪叫声也失效。现在<b>榜首只有这一份状态</b>，规矩是：</p>
 * <ol>
 *   <li><b>服务端</b>是唯一权威：只有 {@code PigLeaderboard#recomputeTopPig}（重算 / 跨月清零）
 *       能决定它的值；</li>
 *   <li><b>客户端只镜像</b>：收到同步包时照抄（{@code PlayerIdClientCache#accept}），
 *       <b>断线、切世界、退主菜单一律不许写它</b>——单机下客户端与服务端同一个 JVM，
 *       客户端一写就等于改服务端；</li>
 *   <li>新增代码要读榜首，请一律读 {@link #topPigs()} / {@link #topPigNames()}，别再自己存一份。</li>
 * </ol>
 *
 * <p><b>2026/10/14（用户口径）</b>：榜首从"一个人"改成"<b>分数排行第一的所有玩家</b>"——
 * 并列第一时大家都拿 {@code [最🐷之人]}（猪头、猪叫同样给所有人）。所以这里存的是<b>集合</b>，
 * 判定接口 {@link #isTopPig(UUID)} / {@link #isTopPigName(String)} 语义不变（改成"在集合里"）。</p>
 */
public final class TopPigState {

    /** 榜首们的 UUID（可能不是他们这次上线的那个 UUID，只当线索用）。 */
    private static volatile Set<UUID> topPigs = Set.of();

    /**
     * 榜首们的<b>玩家名</b>（记分板上那份名字，权威且稳定）。
     *
     * <p>2026/10/3 加：<b>UUID 不是稳定身份</b>——同一个名字在 {@code usercache.json} 里可能有
     * 好几条不同 UUID（离线 v3 / 正版 v4 / 某些环境写进去的怪值），实测某位玩家的记录就落在
     * "谁也没在用的那条"上。所以判定"这人是不是榜首"必须<b>同时认名字</b>，
     * 否则强制前缀会落到一个没人用的 UUID 上（局内表现为"前缀在、他自己的 ID/后缀样式全空"，
     * 或者只有记分板那一处显示、其余位置没有）。</p>
     */
    private static volatile Set<String> topPigNames = Set.of();

    private TopPigState() {
    }

    /**
     * 设置榜首（可以并列多人；给空集合 = 当前没有榜首）。
     *
     * @param ids   榜首们的 UUID（可能不是他们这次上线的那个 UUID，只当线索用）
     * @param names 榜首们的玩家名（记分板上的名字；判定榜首以它为准）
     */
    public static void setTopPigs(Collection<UUID> ids, Collection<String> names) {
        topPigs = copyOf(ids);
        topPigNames = copyOf(names);
    }

    /** 清空（客户端断开连接、或服务端重算到"没有榜首"时用）。 */
    public static void clear() {
        topPigs = Set.of();
        topPigNames = Set.of();
    }

    /** 当前榜首们的 UUID（可能为空集，永不 {@code null}）。 */
    public static Set<UUID> topPigs() {
        return topPigs;
    }

    /** 当前榜首们的玩家名（可能为空集，永不 {@code null}；按记分板名字排序）。 */
    public static Set<String> topPigNames() {
        return topPigNames;
    }

    /** 这名玩家（按 UUID）是不是当前榜首之一。注意 UUID 可能对不上，判定时优先用名字。 */
    public static boolean isTopPig(UUID id) {
        return id != null && topPigs.contains(id);
    }

    /** 这个<b>玩家名</b>是不是当前榜首之一（2026/10/3 起，这才是主要判据）。 */
    public static boolean isTopPigName(String name) {
        return name != null && !name.isEmpty() && topPigNames.contains(name);
    }

    /** 拷贝成不可变集合（保持传进来的顺序，便于日志与命令输出稳定）。 */
    private static <T> Set<T> copyOf(Collection<T> source) {
        if (source == null || source.isEmpty()) {
            return Set.of();
        }
        Set<T> copy = new LinkedHashSet<>();
        for (T value : source) {
            if (value != null) {
                copy.add(value);
            }
        }
        return copy.isEmpty() ? Set.of() : Collections.unmodifiableSet(copy);
    }
}
