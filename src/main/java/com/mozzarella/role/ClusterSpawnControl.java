package com.mozzarella.role;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import net.exmo.sre.repair.role.RepairRole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.commands.RoleCountManager;
import org.agmas.harpymodloader.config.HarpyModLoaderConfig;
import org.agmas.harpymodloader.events.GameInitializeEvent;
import org.agmas.harpymodloader.modded_murder.ModdedWeights;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * 集群的"本局有没有集群"闸门（1.14.0.0-alpha.6 起恢复自定义机制，取代 1.6.27.0 之后用的宿主原版路径）。
 *
 * <h3>为什么不能靠宿主原版路径</h3>
 * <p>原版路径靠"集群与所有杀手双向互斥"来逼近"集群出现时全是集群"，但宿主的互斥实现是
 * <b>剔除 + 深度受限补抽</b>（{@code RoleAssignmentManager#removeOpposingJobs}）：它把与已抽中职业互斥的
 * 角色从<b>已选列表</b>里剔掉、按类型计数，再从池子里重新抽补缺额；池里普通杀手还在，补回来的就是
 * 普通杀手，而且递归 {@code maxDepth <= 0} 就直接返回、不会迭代到稳定状态。实测也印证：即使把集群的
 * {@code maxSpawn} 调到 128，仍会出现"集群 + 其它杀手"。</p>
 *
 * <h3>做法：在池子建成前的那一瞬间掷骰并改参数，分发结束后恢复</h3>
 * <ol>
 *   <li><b>等宿主算完本局上限</b>：{@link GameInitializeEvent} 里宿主会用 {@code getRoundMaxCount}
 *       把每个职业本局能不能出、最多出几个写进 {@code Harpymodloader.ROLE_MAX}（人数门槛、地图、
 *       各职业自己的 {@code enable_chance} 都在这一步结算）。本类在这一步**只做记账**，
 *       记下开局人数与服务器。</li>
 *   <li><b>建池读取点掷骰</b>（{@code ClusterPoolGateMixin} → {@code RoleAssignmentPool#createInternal}
 *       的 HEAD，,全世界唯一读权重与 {@code ROLE_MAX} 的地方）：先按<b>本局真正启用的杀手池</b>
 *       算概率，再掷骰，再改写参数。这样才能做到"同等权重下，集群与常规杀手的出现概率相等"：
 *       <pre>p = 集群自身概率闸门 × [1 − ∏<sub>j=0..名额数−1</sub>(1 − 集群权重 / (T − j))]</pre>
 *       <ul>
 *         <li>{@code T} = <b>本局启用的其它杀手权重之和 + 集群自己的权重</b>
 *             （"启用"= 进杀手池 ∧ 未被禁用名单/名册挡掉 ∧ 本局 {@code ROLE_MAX > 0}）；</li>
 *         <li>{@code 名额数} = 宿主口径 {@code RoleCountManager.getKillerCount(人数)}（= 人数 / 6，18 人局 = 3）；</li>
 *         <li>把集群当成池里<b>一个权重为 {@code w} 的普通成员</b>来算"至少被抽中一次"的概率，
 *             所以 <b>权重与常规杀手相同时，出现率就与常规杀手相等</b>（除集群外每个职业每局只能被抽中一次，
 *             所以用不放回连乘；若池里还有别的职业被设了大权重，这里会略有偏差）。</li>
 *       </ul>
 *     </li>
 *   <li><b>通过 → 必定出现且只能出现集群</b>：`ROLE_MAX[集群] = 99`、把<b>其它杀手池职业的数量全压成 0</b>
 *       （杀手池里只剩集群），再补上"权重拉到 {@value #FORCE_WEIGHT}"与"其它杀手临时进禁用名单"两手。</li>
 *   <li><b>不通过 → 本局不可能出现集群</b>：`ROLE_MAX[集群] = 0` + 集群临时进禁用名单。
 *       ⚠️ <b>权重写 0 不算禁用</b>：{@code ModdedWeights#getRoleWeight} 对"缺项/≤0"一律回退 {@code 1.0f}，
 *       所以禁用只能走"数量为 0"或禁用名单，本类两条都用上了。</li>
 *   <li><b>恢复</b>（{@code OnGameStarted}／{@code OnGameTrueStarted}／{@code OnGameEnd}，
 *       外加下一个服务端 tick 结束时的兜底，以及每局开局前的自愈式恢复）：把权重表条目、禁用名单、
 *       {@code useCustomRoleWeights}、被改过的每一个 {@code ROLE_MAX} 按快照写回。</li>
 * </ol>
 *
 * <h3>为什么掷骰必须晚到建池那一刻</h3>
 * <p>一局到底启用了哪些杀手，只有宿主 {@code InitModRolesMax#autoRoleMaxCount} 跑完（它按
 * {@code spawn_info} 逐职业结算 {@code ROLE_MAX}）才知道；而那一步和本类同时挂在
 * {@code GameInitializeEvent} 上，<b>调用顺序取决于监听器注册顺序</b>。把掷骰放到建池读取点，
 * 既保证读到的 {@code ROLE_MAX} 是本局的最终值，又保证一定早于池子读取——所以闸门不依赖加载顺序。
 * （alpha.10 及之前是在事件里掷骰，分母只能拿"全部杀手池职业"，实测把你的 10 个启用杀手算成了 66 个，
 * 于是同样权重下算出来的概率只有实际的三分之一左右。）</p>
 *
 * <h3>为什么"会写盘的改写"要留到建池前才做</h3>
 * <p>{@code roleWeights}／{@code useCustomRoleWeights}／{@code disabled} 都是
 * {@code HarpyModLoaderConfig} 的字段，会被 {@code HarpyModLoaderConfig.HANDLER.save()} <b>写进磁盘</b>；
 * 而宿主的 {@code InitModRolesMax#autoChangePresent}（自动切换预设）就在
 * {@code GameInitializeEvent} 里可能调 {@code save()}。现在这些改写本来就只发生在建池读取点，
 * 脏窗口只覆盖"建池 → 开局事件"这一段纯读取的过程，配置不会被写脏。</p>
 *
 * <h3>覆盖不到的情况（宿主限制，非本闸门能修）</h3>
 * <ul>
 *   <li>{@code /forcerole} 之类的强制职业注入直接 {@code rolePool.add}，<b>既不查 {@code ROLE_MAX}
 *       也不查禁用名单</b>，"不通过"的局里被钉成集群的玩家照样是集群；</li>
 *   <li>集群被名册/禁用表禁用时它根本不进池，本类在掷骰前就能发现并跳过
 *       （{@link SREDisableManager#isRoleDisabled}，外加第 212 项起自己直读禁用名单的
 *       {@link #disabledByConfig(String)}）；</li>
 *   <li>"通过"只保证<b>杀手名额全是集群</b>，不保证轮抽候选里每人都有集群
 *       （候选是整池洗牌后的随机切片）。</li>
 * </ul>
 */
public final class ClusterSpawnControl {

    /** 强制出现时的权重（设计稿给的数；与"数量"那一手双保险）。 */
    public static final float FORCE_WEIGHT = 99999999f;

    /** 强制出现时给 {@code ROLE_MAX} 的上限（够占满任意人数局的杀手名额）。 */
    private static final int FORCE_MAX = 99;

    private static SRERole clusterRole;

    /** 被改过的 {@code ROLE_MAX} 条目（用于精确还原：原本没有条目的要删掉）。 */
    private static final class RoleMaxBackup {
        final ResourceLocation id;
        final boolean present;
        final int value;

        RoleMaxBackup(ResourceLocation id, boolean present, int value) {
            this.id = id;
            this.present = present;
            this.value = value;
        }
    }

    // ---- 保存下来的"配置值"（掷骰前快照） ----
    private static boolean hasSnapshot;
    private static final ArrayList<RoleMaxBackup> prevRoleMaxes = new ArrayList<>();
    private static boolean prevUseCustomWeights;
    private static boolean prevWeightPresent;
    private static float prevWeight;

    /** 本局被我们临时加进宿主"禁用职业"名单的 id（恢复时逐个移除，不动用户原本的条目）。 */
    private static final ArrayList<String> addedDisabled = new ArrayList<>();

    // ---- 本局状态 ----
    /** 开局事件已到、等着建池时掷骰。 */
    private static boolean roundArmed;
    /** 本局掷过骰了（建池钩子一局会被调多次，只掷一次）。 */
    private static boolean rolled;
    /** 本局改写已生效、等着恢复。 */
    private static boolean applied;
    private static boolean passed;
    private static int rollTick;
    private static int playerCount;
    private static ServerLevel level;
    private static MinecraftServer server;
    /** 建池钩子里第一次施加时的日志开关。 */
    private static boolean hookLogged;

    private ClusterSpawnControl() {
    }

    public static void register(SRERole cluster) {
        clusterRole = cluster;
        GameInitializeEvent.EVENT.register((level, game, players) -> prepareRound(level, players.size()));
        OnGameStarted.EVENT.register(level -> restore("game started"));
        OnGameTrueStarted.EVENT.register(level -> restore("true started"));
        OnGameEnd.EVENT.register((level, game) -> restore("game end"));
        ServerTickEvents.END_SERVER_TICK.register(ClusterSpawnControl::tickRestore);
    }

    /** 本局掷骰结果（供日志/调试）。 */
    public static boolean passedThisRound() {
        return passed;
    }

    /**
     * 开局记账：恢复上一局的痕迹、记下本局人数与服务器，等建池那一刻再掷骰。
     *
     * <p>运行在 {@link GameInitializeEvent} 里——<b>此刻不能掷骰</b>：宿主的
     * {@code InitModRolesMax#autoRoleMaxCount} 与本监听器同挂在这个事件上，谁先谁后取决于注册顺序，
     * 而它才是结算"本局启用了哪些杀手"的那一步。</p>
     */
    private static void prepareRound(ServerLevel serverLevel, int players) {
        if (clusterRole == null) {
            return;
        }
        restore("previous round"); // 自愈：上一局没恢复干净就先恢复
        level = serverLevel;
        server = serverLevel == null ? null : serverLevel.getServer();
        playerCount = players;
        roundArmed = true;
        rolled = false;
        applied = false;
        hookLogged = false;
        rollTick = server == null ? 0 : server.getTickCount();
    }

    /**
     * 建池读取点的施加入口（由 {@code ClusterPoolGateMixin} 挂在
     * {@code RoleAssignmentPool#createInternal} 的 HEAD 上调用）。
     *
     * <p>一局里每个池（Killer / Vigilante / Neutrals / Civilian）都会调一次：<b>第一次</b>掷骰并施加，
     * 之后只做幂等的再施加（宿主算完上限后若还有别的监听器动过 {@code ROLE_MAX}，这里也能纠正回来）。</p>
     *
     * @param poolName 池名，仅用于日志
     */
    public static void applyBeforePoolBuild(String poolName) {
        if (!roundArmed || clusterRole == null) {
            return;
        }
        if (!rolled) {
            rollAndApply(poolName);
            return;
        }
        if (!applied) {
            return;
        }
        applyRoleMaxLimits();
        applyConfigLevers();
    }

    // ==================== 掷骰与应用 ====================

    private static void rollAndApply(String poolName) {
        rolled = true;
        String blocked = hostBlockReason();
        if (blocked != null) {
            roundArmed = false; // 这一局不管了（宿主的硬闸门本来就会把它算成 ROLE_MAX = 0）
            com.mozzarella.MozzarellaMod.LOGGER.info("Cluster gate: skip, {}", blocked);
            return;
        }

        snapshot();

        float chance = roleChance();
        float weight = weightOf(clusterRole);
        float[] others = enabledOtherKillers();
        int enabledKillers = (int) others[0];
        // 把集群当成池里一个权重为 weight 的普通成员：T = 其它启用杀手权重和 + 集群权重
        float poolWeight = others[1] + weight;
        int slots = Math.max(1, RoleCountManager.getKillerCount(playerCount));
        // 除集群外每个职业每局只能被抽中一次（ROLE_MAX 基本都是 1）→ 用"不放回"连乘
        double miss = 1d;
        for (int j = 0; j < slots; j++) {
            double denominator = poolWeight - j;
            if (denominator <= 0d) {
                break;
            }
            miss *= Math.max(0d, 1d - weight / denominator);
        }
        float natural = (float) (1d - miss);
        float probability = Math.min(1f, chance * natural);
        passed = probability >= 1f || ThreadLocalRandom.current().nextFloat() < probability;

        applyRoleMaxLimits();
        applyConfigLevers();
        applied = true;
        com.mozzarella.MozzarellaMod.LOGGER.info(
                "Cluster gate: players={} chance={} weight={} enabledKillers={} poolWeight={} slots={} p={} -> {}"
                        + " (pool={})",
                playerCount, chance, weight, enabledKillers, poolWeight, slots, probability,
                passed ? "FORCE" : "DENY", poolName);
    }

    /**
     * 宿主的硬闸门（与 {@code SRERole#getRoundMaxCount} 的非随机部分一致）：
     * 人数门槛、人数上限、地图名单、地图特性、禁用状态。
     *
     * @return 不符合的原因；全部符合返回 {@code null}
     */
    private static String hostBlockReason() {
        var info = clusterRole.spawnInfo;
        if (info.maxSpawn == 0) {
            return "maxSpawn=0 (disabled in config)";
        }
        if (info.minEnabledPlayer >= 0 && playerCount < info.minEnabledPlayer) {
            return playerCount + " player(s) < min " + info.minEnabledPlayer;
        }
        if (info.maxEnabledPlayer >= 0 && playerCount > info.maxEnabledPlayer) {
            return playerCount + " player(s) > max " + info.maxEnabledPlayer;
        }
        if (SREDisableManager.isRoleDisabled(clusterRole)) {
            return "role disabled by roster/config";
        }
        // 第 212 项（用户 10/1）：上面那个宿主辅助函数在客户端 JVM（单机整合服务器也是 EnvType.CLIENT）
        // 会走 client 分支直接放行，根本读不到 config.disabled，所以这里自己再读一次禁用名单。
        if (disabledByConfig(key())) {
            return "role disabled by config (disabled list)";
        }
        try {
            if (level != null) {
                var areas = AreasWorldComponent.KEY.get(level);
                if (areas != null && areas.mapName != null) {
                    if (!info.map.isEmpty() && !info.map.contains(areas.mapName)) {
                        return "map " + areas.mapName + " not in configured map list";
                    }
                    if (!clusterRole.canSpawnInMap(areas.mapName, areas.areasSettings)) {
                        return "map " + areas.mapName + " feature check failed";
                    }
                }
            }
        } catch (Throwable ignored) {
            // 地图组件拿不到时不拦（与宿主 autoRoleMaxCount 的容错一致）
        }
        return null;
    }

    /** 集群自身的概率闸门：{@code enableChance < 0} 表示不判定（视为 1.0）。 */
    private static float roleChance() {
        int raw = clusterRole.spawnInfo.enableChance;
        if (raw < 0) {
            return 1f;
        }
        return Math.min(1f, raw / 10000f);
    }

    /** 与宿主一致的口径：表里缺项或 ≤0 都按 1.0 算（所以"设 0 = 禁用"是不成立的）。 */
    private static float weightOf(SRERole role) {
        try {
            float w = ModdedWeights.getRoleWeight(role);
            return w <= 0f ? 1f : w;
        } catch (Throwable ignored) {
            return 1f;
        }
    }

    /**
     * 判断某职业会不会进杀手池（抄自 {@code RoleAssignmentPool.create("Killer", …)} 的过滤条件）：
     * {@code isKiller()}（{@code canUseKiller} 且非平民/中立/杀手中立）、非原版职业、非特殊模式职业、
     * 非"维修"职业。
     */
    private static boolean isKillerPoolRole(SRERole role) {
        return role.isKiller()
                && !Harpymodloader.VANNILA_ROLES.contains(role)
                && !role.isOtherModeRole()
                && !(role instanceof RepairRole);
    }

    /**
     * 本局<b>真正会进杀手池</b>的判定（三者同时成立）：
     * ① 命中杀手池过滤条件；② 没有被禁用名单/名册挡掉；③ 本局 {@code ROLE_MAX > 0}
     * （宿主按 {@code spawn_info} 结算的结果：人数门槛、地图、该职业自己的概率闸门）。
     *
     * <p>第 ③ 条要读本局结算后的 {@code ROLE_MAX}，所以只能在建池读取点算。</p>
     */
    private static boolean isEnabledThisRound(SRERole role) {
        Integer max = Harpymodloader.ROLE_MAX.get(role.identifier());
        if (max != null && max <= 0) {
            return false;
        }
        // 第 212 项（用户 10/1）：与 hostBlockReason 同一处漏洞——客户端 JVM 下宿主那个辅助函数读不到
        // config.disabled，所以这里补上自读判定，保证"其它启用杀手"的分母不会把被禁用的职业算进去。
        return !SREDisableManager.isRoleDisabled(role) && !disabledByConfig(role.identifier().toString());
    }

    /** 本局启用的其它杀手：返回 {@code {数量, 权重和}}（不含集群）。 */
    private static float[] enabledOtherKillers() {
        int n = 0;
        float total = 0f;
        for (SRERole role : new ArrayList<>(TMMRoles.ROLES.values())) {
            if (role == null || role == clusterRole || !isKillerPoolRole(role) || !isEnabledThisRound(role)) {
                continue;
            }
            n++;
            total += weightOf(role);
        }
        return new float[] { n, total };
    }

    // ==================== 两手施加 ====================

    /**
     * "数量"那一手（只碰 {@code ROLE_MAX}，不落盘）：
     * 通过 → 集群 99、其它杀手 0；不通过 → 集群 0。
     */
    private static void applyRoleMaxLimits() {
        Harpymodloader.setRoleMaximum(clusterRole, passed ? FORCE_MAX : 0);
        if (!passed) {
            return;
        }
        // 通过时把其它杀手池职业的数量压成 0：杀手池里只剩集群，于是"只能出现集群"是确定的，
        // 不依赖权重比例（权重表被关掉、被改写都不影响）。
        for (SRERole role : new ArrayList<>(TMMRoles.ROLES.values())) {
            if (role == null || role == clusterRole || !isKillerPoolRole(role)) {
                continue;
            }
            Harpymodloader.setRoleMaximum(role, 0);
        }
    }

    /**
     * "配置"那一手（只在建池读取点做，因为这几个字段可能被宿主写盘）：
     * 通过 → 权重拉到 {@value #FORCE_WEIGHT}、必要时打开 {@code useCustomRoleWeights}、其它杀手进禁用名单；
     * 不通过 → 集群进禁用名单。
     */
    private static void applyConfigLevers() {
        HarpyModLoaderConfig config = configOrNull();
        if (!passed) {
            // 不通过：只加禁用名单（外加早已写好的 ROLE_MAX = 0）。
            // 刻意不写权重表——权重 0 不是禁用，写了只会让人误以为生效。
            tempDisable(clusterRole);
            return;
        }
        if (config != null && !config.useCustomRoleWeights) {
            // 权重表关掉时权重根本不参与抽取，这里临时打开（快照里存了原值，恢复时写回）
            config.useCustomRoleWeights = true;
        }
        Map<String, Float> weights = weightsTable();
        if (weights != null) {
            weights.put(key(), FORCE_WEIGHT);
        }
        int disabled = 0;
        for (SRERole role : new ArrayList<>(TMMRoles.ROLES.values())) {
            if (role == null || role == clusterRole || !isKillerPoolRole(role)) {
                continue;
            }
            if (tempDisable(role)) {
                disabled++;
            }
        }
        if (disabled > 0 && !hookLogged) {
            hookLogged = true;
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "Cluster gate: temporarily disabled {} other killer role(s) for this round", disabled);
        }
    }

    // ==================== 快照与恢复 ====================

    private static void snapshot() {
        prevRoleMaxes.clear();
        backupRoleMax(clusterRole);
        for (SRERole role : new ArrayList<>(TMMRoles.ROLES.values())) {
            if (role != null && role != clusterRole && isKillerPoolRole(role)) {
                backupRoleMax(role);
            }
        }

        Map<String, Float> weights = weightsTable();
        String id = key();
        prevWeightPresent = weights != null && weights.containsKey(id);
        prevWeight = prevWeightPresent ? weights.get(id) : 1f;
        HarpyModLoaderConfig config = configOrNull();
        prevUseCustomWeights = config != null && config.useCustomRoleWeights;
        hasSnapshot = true;
    }

    private static void backupRoleMax(SRERole role) {
        ResourceLocation id = role.identifier();
        Integer current = Harpymodloader.ROLE_MAX.get(id);
        prevRoleMaxes.add(new RoleMaxBackup(id, current != null, current == null ? 0 : current));
    }

    /** 把快照写回去。 */
    private static void restore(String reason) {
        if (!applied && !hasSnapshot && !roundArmed) {
            return;
        }
        if (!rolled && roundArmed) {
            // 建池钩子没跑到（mixin 没生效？）：本局闸门没起作用，集群按权重正常参与抽取
            com.mozzarella.MozzarellaMod.LOGGER.warn(
                    "Cluster gate: pool-build hook never fired this round - ClusterPoolGateMixin is not applied? "
                            + "The cluster will spawn by plain pool weights this round.");
        }
        if (clusterRole != null && hasSnapshot) {
            Map<String, Float> weights = weightsTable();
            if (weights != null) {
                if (prevWeightPresent) {
                    weights.put(key(), prevWeight);
                } else {
                    weights.remove(key());
                }
            }
            HarpyModLoaderConfig config = configOrNull();
            if (config != null) {
                config.useCustomRoleWeights = prevUseCustomWeights;
            }
            for (RoleMaxBackup backup : prevRoleMaxes) {
                if (backup.present) {
                    Harpymodloader.ROLE_MAX.put(backup.id, backup.value);
                } else {
                    Harpymodloader.ROLE_MAX.remove(backup.id);
                }
            }
        }
        prevRoleMaxes.clear();
        restoreDisabled();
        if (applied) {
            com.mozzarella.MozzarellaMod.LOGGER.debug("Cluster gate restored ({})", reason);
        }
        applied = false;
        roundArmed = false;
        hasSnapshot = false;
    }

    /** 兜底：掷骰那一 tick 之后的第一个服务端 tick 结束时恢复（无需等开局事件）。 */
    private static void tickRestore(MinecraftServer tickingServer) {
        if (applied && tickingServer.getTickCount() > rollTick) {
            restore("tick fallback");
        }
    }

    // ==================== 宿主侧小工具 ====================

    /**
     * 临时把职业加进宿主的「禁用职业」名单（{@code HarpyModLoaderConfig#disabled}）。
     *
     * <p>宿主在建池时用 {@code SREDisableManager#isRoleDisabled} 过滤职业，被禁用的职业
     * <b>根本不进池</b>——比"数量设 0"更靠前、更彻底。只记录本来不在名单里的 id，
     * {@link #restoreDisabled} 时逐个移除，绝不碰用户原有的条目。</p>
     *
     * @return 是否真的加进去了（本来就在名单里则返回 false）
     */
    private static boolean tempDisable(SRERole role) {
        if (role == null) {
            return false;
        }
        HarpyModLoaderConfig config = configOrNull();
        if (config == null) {
            return false;
        }
        if (config.disabled == null) {
            config.disabled = new ArrayList<>();
        }
        String id = role.identifier().toString();
        if (config.disabled.contains(id)) {
            return false;
        }
        config.disabled.add(id);
        addedDisabled.add(id);
        return true;
    }

    /** 把本局临时加进禁用名单的 id 全部移除。 */
    private static void restoreDisabled() {
        if (addedDisabled.isEmpty()) {
            return;
        }
        HarpyModLoaderConfig config = configOrNull();
        if (config != null && config.disabled != null) {
            config.disabled.removeAll(addedDisabled);
        }
        addedDisabled.clear();
    }

    private static String key() {
        return clusterRole.identifier().toString();
    }

    private static HarpyModLoaderConfig configOrNull() {
        try {
            return HarpyModLoaderConfig.HANDLER.instance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 第 212 项（用户 10/1）：<b>自己直接读一次</b>宿主的「禁用职业」名单（{@code config.disabled}）。
     *
     * <p>为什么不能只信 {@link SREDisableManager#isRoleDisabled}：它在客户端 JVM（单机整合服务器也是
     * {@code EnvType.CLIENT}）走 client 分支，只要 {@code RoleManageConfigUI.RoleEnableStatus} 非空就
     * 置内部标记后<b>直接 {@code return false}</b>，压根不会去读 {@code config.disabled}。于是
     * {@code /setEnabledRole mozzarella:cluster false} 写进 {@code config\harpymodloader.json} 之后，
     * 我们的闸门仍然放行 → 掷骰 → 照旧分配集群。自读名单能堵住这条漏洞。</p>
     *
     * <p>{@link #addedDisabled} 里是我们自己为 DENY/强制出现临时塞进去的条目（下一局
     * {@code prepareRound} 会还原），必须排除掉，否则会被当成"用户禁用"。</p>
     *
     * @param id 职业 id 字符串（{@code ResourceLocation#toString()}）
     */
    private static boolean disabledByConfig(String id) {
        if (id == null || addedDisabled.contains(id)) {
            return false;
        }
        HarpyModLoaderConfig config = configOrNull();
        return config != null && config.disabled != null && config.disabled.contains(id);
    }

    private static Map<String, Float> weightsTable() {
        HarpyModLoaderConfig config = configOrNull();
        if (config == null || config.roleWeights == null) {
            return null;
        }
        return config.roleWeights;
    }
}
