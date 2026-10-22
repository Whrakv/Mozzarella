package com.mozzarella.role;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.wifi.starrailexpress.api.SRERole;
import org.agmas.harpymodloader.config.HarpyModLoaderConfig;

/**
 * 「新职业实装后一周内权重限时 ×3」（1.14.0.0 第 4 项；2026/9/30 按用户口径改写）。
 *
 * <h3>现在是怎么做的</h3>
 * <p>口径（用户 9/30 确认）：<b>限时提升本质上就是 {@code /setRoleWeight <职业> 3.0}</b>——
 * 把权重表里那一条真的写成 <b>3.0 并落盘</b>，于是用户能在自己的
 * {@code config/harpymodloader.json} 里看到它，也能用 {@code /setRoleWeight XXX 1.0} 调回正常水平。</p>
 *
 * <p>旧实现是"建池那一刻临时把现值 ×3、同一 tick 还原"：用户永远看不到、也就无法手动调回，
 * 这正是本轮要改掉的地方。现在只在建池前<b>确保</b>那几条是 3.0（写一次、落盘、此后幂等）。</p>
 *
 * <h3>用户手动改回之后</h3>
 * <p>本会话内记下"这条被手动改过"（值不再是 3.0），<b>不再插手</b>——否则用户
 * {@code /setRoleWeight XXX 1.0} 调回后，下一次建池又会被自动盖成 3.0。</p>
 *
 * <h3>窗口</h3>
 * <p>每条记录 = 实装日期 + 这批职业的 id，窗口按"实装后一周"算：{@code [实装日 00:00, 实装日+7 天)}。
 * 日期用服务器本机时区。窗口过期后本类完全不动作（不写权重也不写日志），
 * 已经写进去的 3.0 <b>留着</b>由用户自己决定要不要调回。</p>
 *
 * <h3>注意</h3>
 * <p>权重表开关 {@code useCustomRoleWeights} 关掉时权重根本不参与抽取，本机制自然失效
 * （这种情况只打一条 WARN，不去替用户打开那个开关——打开会连带改动所有职业的权重）。</p>
 */
public final class NewRoleBoost {

    /** 提升后的权重（口径：等于 {@code /setRoleWeight <职业> 3.0}）。 */
    public static final float BOOST = 3.0f;

    /** 窗口长度：实装后一周（含实装日当天）。 */
    private static final int WINDOW_DAYS = 7;

    /**
     * 实装日期（{@code yyyy-MM-dd}，服务器本机时区）→ 当天实装的职业 id。
     *
     * <p>加新职业时在这里补一行即可；窗口过期后这行会自然失效，不必回来删。</p>
     */
    private static final LinkedHashMap<String, List<String>> RELEASES = new LinkedHashMap<>();

    static {
        // 1.14.0.0 的四位新职业：2026-10-02 实装，窗口到 2026-10-09 00:00 为止（不含 10/9）
        // 第 214 项（用户 10/1）：玩原神的（mozzarella:genshin_player）未实装，撤掉它的限时提升。
        RELEASES.put("2026-10-02", List.of(
                "mozzarella:houshou_margo",   // 宝生玛格
                "mozzarella:nikaido_hiro",    // 二阶堂希罗
                "mozzarella:tono_hanna",      // 远野汉娜
                "mozzarella:oil_can_apples")); // 富士犯
    }

    /** 本会话里被我们写成 3.0 的那些职业（用来识别"用户后来手动改过"）。 */
    private static final java.util.Set<String> WROTE = new java.util.HashSet<>();

    /** 用户手动改过、本会话不再插手的职业。 */
    private static final java.util.Set<String> OVERRIDDEN = new java.util.HashSet<>();

    private static boolean warnedNoWeights;

    private NewRoleBoost() {
    }

    /** 无需注册任何事件：写入发生在建池前那一钩子（见 {@code ClusterPoolGateMixin}）。 */
    public static void register() {
        // 保留空实现：历史上这里挂过 END_SERVER_TICK 的"同 tick 还原"，现在不需要还原了。
    }

    /**
     * 建池读取点（由 {@code ClusterPoolGateMixin} 在建池 HEAD 调用）：把窗口内的职业权重
     * <b>确保</b>为 {@link #BOOST}。
     *
     * <p>幂等：已经是 3.0 的直接跳过，不重复落盘。</p>
     *
     * @param poolName 池名，仅用于日志
     */
    public static void applyBeforePoolBuild(String poolName) {
        List<String> ids = activeRoleIds();
        if (ids.isEmpty()) {
            return;
        }
        HarpyModLoaderConfig config = configOrNull();
        if (config == null || config.roleWeights == null) {
            return;
        }
        if (!config.useCustomRoleWeights) {
            if (!warnedNoWeights) {
                warnedNoWeights = true;
                com.mozzarella.MozzarellaMod.LOGGER.warn(
                        "New role boost is active but HarpyModLoaderConfig#useCustomRoleWeights is off "
                                + "- the boost has no effect until custom weights are enabled");
            }
            return;
        }
        Map<String, Float> table = config.roleWeights;
        boolean changed = false;
        for (String id : ids) {
            if (OVERRIDDEN.contains(id)) {
                continue; // 用户已经手动改过：本会话不再插手
            }
            Float current = table.get(id);
            if (current != null && Math.abs(current - BOOST) < 1.0e-4f) {
                WROTE.add(id); // 已经是 3.0（我们写的或用户自己写的）：记下来，便于日后识别"被改回去"
                continue;
            }
            if (WROTE.contains(id)) {
                // 我们写进去过 3.0，现在不是了 → 用户手动改的，让位
                OVERRIDDEN.add(id);
                WROTE.remove(id);
                com.mozzarella.MozzarellaMod.LOGGER.info(
                        "New role boost: {} was changed by hand (now {}) - leaving it alone from now on",
                        id, current);
                continue;
            }
            table.put(id, BOOST);
            WROTE.add(id);
            changed = true;
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "New role boost: weight of {} set to {} (window {})", id, BOOST, activeWindowText());
        }
        if (changed) {
            try {
                HarpyModLoaderConfig.HANDLER.save();
            } catch (Throwable t) {
                com.mozzarella.MozzarellaMod.LOGGER.warn("New role boost: failed to save weights", t);
            }
        }
        if (changed) {
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "New role boost applied before pool build ({})", poolName);
        }
    }

    /** 该职业此刻的配置权重（表里没有 = 默认 1.0）。 */
    public static float currentWeight(String roleId) {
        HarpyModLoaderConfig config = configOrNull();
        Map<String, Float> table = config == null ? null : config.roleWeights;
        if (table == null) {
            return 1.0f;
        }
        Float v = table.get(roleId);
        return v == null ? 1.0f : v;
    }

    /** 权重表里所有"不等于 1.0"的条目（调试 / 查询命令用），按 id 排序。 */
    public static List<Map.Entry<String, Float>> nonDefaultWeights() {
        HarpyModLoaderConfig config = configOrNull();
        Map<String, Float> table = config == null ? null : config.roleWeights;
        if (table == null) {
            return List.of();
        }
        return table.entrySet().stream()
                .filter(e -> e.getValue() == null || Math.abs(e.getValue() - 1.0f) > 1.0e-4f)
                .sorted(Map.Entry.comparingByKey())
                .toList();
    }

    /**
     * 第 181 项（用户 2026/9/30）：当前处于"限时提升"窗口内的一条记录。
     *
     * @param roleId 职业 id
     * @param start  窗口起（含）
     * @param end    窗口止（不含）
     */
    public record BoostWindow(String roleId, LocalDate start, LocalDate end) {
    }

    /** 当前处于提升窗口内的职业与窗口起止（{@code [start, end)}），供查询命令用。 */
    public static List<BoostWindow> activeWindows() {
        LocalDate today = LocalDate.now();
        List<BoostWindow> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : RELEASES.entrySet()) {
            LocalDate start;
            try {
                start = LocalDate.parse(e.getKey());
            } catch (DateTimeParseException ex) {
                continue; // activeRoleIds 已经报过一次
            }
            LocalDate end = start.plusDays(WINDOW_DAYS);
            if (today.isBefore(start) || !today.isBefore(end)) {
                continue;
            }
            for (String id : e.getValue()) {
                out.add(new BoostWindow(id, start, end));
            }
        }
        return out;
    }

    /**
     * 第 195 项（用户 10/1）：<b>代码里写着的全部</b>提升窗口（含尚未生效 / 已过期的），
     * 按实装日期升序。查询命令用这一份——用户要的是"程序里有写就一直列出来，并附生效时间范围"，
     * 而不是"只有今天正好在窗口里才显示"。
     */
    public static List<BoostWindow> allWindows() {
        List<BoostWindow> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : RELEASES.entrySet()) {
            LocalDate start;
            try {
                start = LocalDate.parse(e.getKey());
            } catch (DateTimeParseException ex) {
                continue;
            }
            LocalDate end = start.plusDays(WINDOW_DAYS);
            for (String id : e.getValue()) {
                out.add(new BoostWindow(id, start, end));
            }
        }
        out.sort(java.util.Comparator.comparing(BoostWindow::start).thenComparing(BoostWindow::roleId));
        return out;
    }

    // ==================== 时间窗 ====================

    /** 当前处于窗口内的职业 id（不在窗口内就返回空表）。 */
    private static List<String> activeRoleIds() {
        LocalDate today = LocalDate.now();
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : RELEASES.entrySet()) {
            LocalDate start;
            try {
                start = LocalDate.parse(e.getKey());
            } catch (DateTimeParseException ex) {
                com.mozzarella.MozzarellaMod.LOGGER.warn("Bad release date in NewRoleBoost: {}", e.getKey());
                continue;
            }
            if (!today.isBefore(start) && today.isBefore(start.plusDays(WINDOW_DAYS))) {
                out.addAll(e.getValue());
            }
        }
        return out;
    }

    /** 日志用：当前生效的窗口文字（没有就是"none"）。 */
    private static String activeWindowText() {
        LocalDate today = LocalDate.now();
        StringBuilder sb = new StringBuilder();
        for (String date : RELEASES.keySet()) {
            try {
                LocalDate start = LocalDate.parse(date);
                if (!today.isBefore(start) && today.isBefore(start.plusDays(WINDOW_DAYS))) {
                    if (sb.length() > 0) {
                        sb.append(", ");
                    }
                    sb.append(start).append(" ~ ").append(start.plusDays(WINDOW_DAYS));
                }
            } catch (DateTimeParseException ignored) {
                // activeRoleIds 已经报过一次
            }
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    private static HarpyModLoaderConfig configOrNull() {
        try {
            return HarpyModLoaderConfig.HANDLER.instance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 供文档/命令查询：某个职业现在是否处于限时提升窗口。 */
    public static boolean isBoosted(SRERole role) {
        return role != null && activeRoleIds().contains(role.identifier().toString());
    }
}
