package com.mozzarella.util;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.game.roles.SpecialGameModeRoles;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 本局"开局阶段"的公共判定（用户 2026/9/30 的检查引出）。
 *
 * <h3>问题是什么</h3>
 * <p>宿主有四种模式在 {@code initializeGame} 里<b>先给全员塞占位角色
 * {@code SpecialGameModeRoles.CUSTOM_PENDING}</b>、等轮选（或选择）结束才发真职业：</p>
 * <ul>
 *   <li>闪电轮抽 {@code SRERoleRotationGameMode}；</li>
 *   <li>单选轮抽 {@code SRERoleRotationSingleSelectGameMode}；</li>
 *   <li>自定义职业 {@code SRECustomRoleGameMode}；</li>
 *   <li>志愿者 {@code SREVolunteerGameMode}。</li>
 * </ul>
 * <p>而 {@code OnGameStarted} 是在<b>发真职业之前</b>触发的（房间号也已经分好），
 * 所以任何"开局按职业做一次"的逻辑在这四种模式下都会看到"场上一个真职业都没有"。
 * 这些模式发完真职业后会手动触发一次 {@code OnGameTrueStarted}；
 * 普通模式的同名事件则是<b>安全时间结束</b>（见 {@code GameMode#tickServerSafeTimeChecker}），
 * 所以补做动作必须自带"本局只做一次"的口子。</p>
 *
 * <h3>怎么用</h3>
 * <pre>
 * // OnGameStarted：照旧做"清空/重置"，但依赖职业的那部分先跳过
 * if (!GamePhase.draftLikeStart()) { grantForRoles(server); }
 *
 * // OnGameTrueStarted：轮选类开局在这一刻补做（普通模式会直接 return）
 * if (!GamePhase.draftLikeStart() || myDoneFlag) return;
 * myDoneFlag = true;
 * grantForRoles(server);
 * </pre>
 *
 * <p>{@link #register()} 由 {@code MozzarellaMod#onInitialize} 调用，负责在每局开局时记账。
 * 也提供两个不带记账的原始信号（{@link #rolesPending} / {@link #clockFrozen}）给
 * 需要"每刻判断"的地方用（例如希罗手机的采样窗口）。</p>
 */
public final class GamePhase {

    /** 本局开局那一刻，场上是否还有人顶着占位角色（或时钟还冻着）。 */
    private static boolean draftLikeStart;

    private GamePhase() {
    }

    /** 每局开局记一次账（由 mod 初始化时挂上）。 */
    public static void register() {
        OnGameStarted.EVENT.register(level -> beginRound(level.getServer()));
    }

    private static void beginRound(MinecraftServer server) {
        draftLikeStart = server != null && (rolesPending(server) || clockFrozen(server));
        if (draftLikeStart) {
            MozzarellaMod.LOGGER.info(
                    "Round start: roles are not handed out yet (draft-like mode) - role-dependent"
                            + " work is deferred to OnGameTrueStarted");
        }
    }

    /** 本局是不是"轮选类"开局：开局那一刻职业还没发下来。 */
    public static boolean draftLikeStart() {
        return draftLikeStart;
    }

    // ==================== 原始信号（可每刻调用） ====================

    /** 场上还有人顶着宿主的占位角色 {@code CUSTOM_PENDING}？ */
    public static boolean rolesPending(MinecraftServer server) {
        if (server == null) {
            return false;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isPendingRole(player)) {
                return true;
            }
        }
        return false;
    }

    /** 宿主的对局时钟还冻着（轮抽 / 志愿者模式在轮选期间会冻；会议也会冻）。 */
    public static boolean clockFrozen(MinecraftServer server) {
        if (server == null) {
            return false;
        }
        return clockFrozen(server.overworld());
    }

    public static boolean clockFrozen(ServerLevel level) {
        if (level == null) {
            return false;
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(level);
        return time != null && time.isTimeFrozen();
    }

    /** 真职业是否已经发下来了（不是占位角色、时钟也没冻）。 */
    public static boolean rolesHandedOut(MinecraftServer server) {
        return !rolesPending(server) && !clockFrozen(server);
    }

    private static boolean isPendingRole(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        SRERole role = game.getRole(player);
        return role != null
                && role.identifier().equals(SpecialGameModeRoles.CUSTOM_PENDING.identifier());
    }
}
