package com.mozzarella.role;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import io.wifi.starrailexpress.game.modes.funny.SRERoleRotationGameMode;
import io.wifi.starrailexpress.game.modes.funny.SRERoleRotationSingleSelectGameMode;
import net.minecraft.server.level.ServerLevel;

/**
 * 集群的<b>开局队伍登记</b>：开局后收集本局所有被分配到集群的玩家，组成共享生命池的队伍
 * （{@link ClusterTeam#initTeam}，生命池初值 = 集群人数）。
 *
 * <p><b>1.6.27.0 起集群走宿主的正常角色分配</b>，本类只负责"登记"，不再做任何生成/替换决策。
 * 生成规则完全交给宿主两条原生机制（见 {@code MozzarellaMod#registerCluster}）：</p>
 * <ul>
 *   <li><b>人数门槛</b>：{@code setDefaultEnableNeededPlayerCount}——不足人数时集群不进池；</li>
 *   <li><b>与所有杀手双向互斥</b>：{@code addTwoWayOpposingRole}——第一个杀手名额抽到集群时，
 *       其余杀手因互斥被剔除、名额只能继续由集群填充（于是全员集群）；反之若先抽到普通杀手，
 *       集群被剔除，本局不再出现。</li>
 * </ul>
 *
 * <p>此前（1.6.27.0 之前）的做法是 {@code ClusterConversion}：集群以 {@code setRoleMaximum(cluster,0)}
 * 排除出随机池，开局后统计杀手数、过"最小杀手数 + 概率"两道门槛，再把<b>全体杀手强制覆盖</b>为集群。
 * 该机制连同 {@code clusterMinKillers} / {@code clusterChancePct} 两个配置项一并删除。</p>
 *
 * <p><b>轮抽模式兼容</b>（沿用旧实现的经验）：轮抽模式（闪电 {@link SRERoleRotationGameMode}、单选
 * {@link SRERoleRotationSingleSelectGameMode}）在 {@code initializeGame} 里先给全员塞
 * {@code CUSTOM_PENDING} 占位角色、抽选结束才发真职业，{@link OnGameStarted} 触发时场上还没有真职业；
 * 这些模式发完真职业后会手动触发 {@link OnGameTrueStarted}，故这里补挂一次登记。
 * 普通模式的 {@code OnGameTrueStarted} 是"安全时间结束"，已被"本局已登记"标志挡住。
 * "是否已登记"以<b>拿到非空集群名单</b>为准——占位阶段名单为空时不消耗登记机会。</p>
 *
 * <p><b>1.14.0.0-alpha.6 修正</b>：此前这里只认闪电轮抽（{@code instanceof SRERoleRotationGameMode}），
 * 单选轮抽同样会触发 {@code OnGameTrueStarted} 却过不了这道判断，导致该模式里集群队伍永远不登记
 * （共享生命／团灭／HUD 全失效）。现在不再判断玩法类型——{@link #roster} 自己会在"名单为空"时退出，
 * 所以任何模式、任何时刻补挂都是安全的，也顺带覆盖了中途才变成集群的情况。</p>
 */
public final class ClusterRoster {

    private final SRERole clusterRole;

    /** 本局是否已登记过队伍。以"拿到非空集群名单"为准，见类注释。 */
    private boolean rosteredThisGame = false;

    public ClusterRoster(SRERole clusterRole) {
        this.clusterRole = clusterRole;
    }

    public void register() {
        OnGameStarted.EVENT.register(this::onGameStarted);
        OnGameTrueStarted.EVENT.register(this::onGameTrueStarted);
    }

    private void onGameStarted(ServerLevel level) {
        ClusterTeam.reset();
        rosteredThisGame = false;
        roster(level);
    }

    /** 轮抽模式补充路径：抽选结束发完真职业后手动触发的 OnGameTrueStarted（普通模式走这里也无害）。 */
    private void onGameTrueStarted(ServerLevel level) {
        roster(level);
    }

    private void roster(ServerLevel level) {
        if (rosteredThisGame) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        Map<UUID, SRERole> roles = game.getRoles();

        Set<UUID> clusters = new HashSet<>();
        for (Map.Entry<UUID, SRERole> e : roles.entrySet()) {
            if (e.getValue() != null && e.getValue().identifier().equals(clusterRole.identifier())) {
                clusters.add(e.getKey());
            }
        }
        if (clusters.isEmpty()) {
            return; // 本局没抽到集群，或轮抽占位阶段尚未发真职业：不消耗登记机会
        }
        rosteredThisGame = true;
        ClusterTeam.initTeam(clusters);
        com.mozzarella.MozzarellaMod.LOGGER.info("Cluster roster: {} member(s) this round", clusters.size());
    }
}
