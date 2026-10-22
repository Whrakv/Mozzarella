package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 集群（cluster）的团队级共享状态——整局静态、随对局重置（仿命运少女 {@link HaiqingState} 的做法）。
 *
 * <p>集群不是个体职业：开局由 {@link ClusterRoster} 收集本局被分配到集群的玩家组成队伍，
 * 之后整支队伍共享一个"生命池"、共享【集群作战】冷却，并有基于 8 格距离的物品冷却增益/惩罚
 * （见 {@code mixin.ClusterItemCooldownMixin}）。所有这些都读这里的共享状态。</p>
 *
 * <h3>成员以"当前角色表"为准，不以开局名单为准</h3>
 * <p>开局名单（{@link #CLUSTER_UUIDS}）只用来记 {@link #getInitialCount() 开局集群数}与生命池初值。
 * <b>谁是集群一律现查角色表</b>（{@link ClusterChangeGuard#isCluster(SRERole)}）——这样：
 * 米莉亚／命运少女的互换把集群身份搬到另一个人身上后，共享生命、团灭、HUD、【集群作战】自动跟人走，
 * 不会出现"换了人还在按旧名单算"的错乱。</p>
 *
 * <p>状态为 murder 单局静态，不持久化（对局本不跨服务器重启）。</p>
 */
public final class ClusterTeam {

    /** 开局登记的集群 UUID（只用于开局集群数/生命池初值，见类注释）。 */
    private static final Set<UUID> CLUSTER_UUIDS = new HashSet<>();

    /** 生命池：初值 = 开局集群数 X，每次致死消耗，归零时全体团灭。 */
    private static int lives = 0;
    /** 开局集群数 X（= 转换时的杀手数），常量，仅作展示/参考。 */
    private static int initialCount = 0;

    /** 团灭进行中守卫：连锁 killPlayer 会重入死亡逻辑，用它避免重复结算。 */
    private static boolean wipeInProgress = false;

    /** 【集群作战】共享冷却结束的游戏刻（level.getGameTime() 基准）；≤ 当前刻表示就绪。 */
    private static long rallyCooldownEndTick = 0;

    private ClusterTeam() {
    }

    /** 每局开始时清空（无论是否达到集群门槛都调用，确保上一局残留不串场）。 */
    public static void reset() {
        CLUSTER_UUIDS.clear();
        lives = 0;
        initialCount = 0;
        wipeInProgress = false;
        rallyCooldownEndTick = 0;
    }

    /** 转换完成后登记整支集群队伍并初始化生命池。 */
    public static void initTeam(Set<UUID> clusters) {
        CLUSTER_UUIDS.clear();
        CLUSTER_UUIDS.addAll(clusters);
        initialCount = clusters.size();
        lives = clusters.size();
        wipeInProgress = false;
    }

    public static boolean isActive() {
        return !CLUSTER_UUIDS.isEmpty();
    }

    /**
     * 这名玩家<b>现在</b>是不是集群——以角色表为准（互换后自动跟人走）。
     * 角色表拿不到（极端情况下组件未就绪）时退化用开局名单。
     */
    public static boolean isCluster(Player player) {
        if (player == null) {
            return false;
        }
        SRERole role = currentRole(player);
        if (role != null) {
            return ClusterChangeGuard.isCluster(role);
        }
        return CLUSTER_UUIDS.contains(player.getUUID());
    }

    /** 该 UUID 是否在<b>开局登记的</b>集群名单里（仅供展示/参考，判断身份请用 {@link #isCluster(Player)}）。 */
    public static boolean wasInitialCluster(UUID uuid) {
        return uuid != null && CLUSTER_UUIDS.contains(uuid);
    }

    private static SRERole currentRole(Player player) {
        try {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            return game == null ? null : game.getRole(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static int getLives() {
        return lives;
    }

    public static int getInitialCount() {
        return initialCount;
    }

    public static boolean isWipeInProgress() {
        return wipeInProgress;
    }

    public static void setWipeInProgress(boolean value) {
        wipeInProgress = value;
    }

    /** 扣减生命池，返回扣减后的剩余生命。 */
    public static int consumeLives(int amount) {
        lives -= amount;
        return lives;
    }

    // ==================== 队伍成员查询 ====================

    /** 本局所有存活的集群玩家（在线 + 存活生存态），按当前角色表现查。 */
    public static List<ServerPlayer> livingClusters(ServerLevel level) {
        List<ServerPlayer> result = new ArrayList<>();
        if (level == null) {
            return result;
        }
        for (ServerPlayer p : level.players()) {
            if (isCluster(p) && GameUtils.isPlayerAliveAndSurvival(p)) {
                result.add(p);
            }
        }
        return result;
    }

    /** {@code center} 半径 {@code radius} 格内（含）的其他存活集群（不含 center 自己）。 */
    public static List<Player> otherClustersWithin(Player center, double radius) {
        List<Player> result = new ArrayList<>();
        if (center == null) {
            return result;
        }
        double r2 = radius * radius;
        for (Player other : center.level().players()) {
            if (other == center || !isCluster(other) || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (other.distanceToSqr(center) <= r2) {
                result.add(other);
            }
        }
        return result;
    }

    /**
     * 该集群是否"孤立"——与最近的其他存活集群距离 > 配置半径。
     * （集群只会一起死，不存在只剩 1 个集群的情况，故这里纯按距离判定。）
     */
    public static boolean isIsolated(Player cluster) {
        double radius = MozzarellaConfig.get().clusterProximityBlocks;
        return otherClustersWithin(cluster, radius).isEmpty();
    }

    // ==================== 【集群作战】共享冷却 ====================

    public static boolean isRallyOnCooldown(ServerLevel level) {
        return level.getGameTime() < rallyCooldownEndTick;
    }

    public static void startRallyCooldown(ServerLevel level, int seconds) {
        rallyCooldownEndTick = level.getGameTime() + (long) seconds * 20L;
    }
}
