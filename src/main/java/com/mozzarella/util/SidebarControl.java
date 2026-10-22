package com.mozzarella.util;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

/**
 * 第 239 项（用户 10/1）：<b>局内自动隐藏右侧记分板，局结束的等待期再自动显示回来</b>。
 *
 * <p>用户口径："只需要切换显示状态即可，<b>不应该切换当前显示的记分板</b>。"</p>
 *
 * <h3>做法</h3>
 * <ul>
 *   <li>原版侧栏就是「显示槽位 {@code DisplaySlot.SIDEBAR} 指向哪一块 objective」，
 *       传 {@code null} 即隐藏（{@code Scoreboard#setDisplayObjective}）。
 *       我们<b>只动这个槽位</b>：开局记下当前那一块（可能是 {@code null}）→ 置空隐藏；
 *       等待期再把记下的那一块放回去，全程不改 objective 本身、也不换别的 objective。</li>
 *   <li>局内如果有别的东西（地图数据包 {@code scoreboard objectives setdisplay}、其它模组）又把侧栏设起来，
 *       每刻兜底会再压一次——保证整局都是隐藏的。</li>
 *   <li>时机：开始用宿主的 {@link OnGameStarted}（第 239 项只需"局内/局外"这个信息，
 *       <b>不</b>依赖职业是否已发放，所以不必等 {@code OnGameTrueStarted}；轮选类模式也没问题）；
 *       结束用 {@link OnGameEnd}（宿主在 {@code GameUtils} 的收尾流程里触发，正是等待期开始）。
 *       另外每刻用 {@code SREGameWorldComponent#isRunning()} 做兜底状态核对：
 *       该隐藏没隐藏（例如服务器中途重开）就补隐藏，该恢复没恢复（例如被强停、没走到 OnGameEnd）就补恢复。</li>
 * </ul>
 *
 * <p>注意：宿主自己<b>不</b>写侧栏（源码里没有任何 {@code setDisplayObjective}），
 * 所以被隐藏/恢复的通常是地图数据包或其它模组设的那一块——恢复时若已经有一块在显示
 * （宿主/地图在结束时自己设了新的），我们<b>以它为准</b>，只把状态收回来、不再覆盖。</p>
 */
public final class SidebarControl {

    /** 右侧记分板就是 SIDEBAR 这个显示槽位。 */
    private static final DisplaySlot SLOT = DisplaySlot.SIDEBAR;

    /** 我们当前是否正压着侧栏（局内 = true）。 */
    private static volatile boolean hidden;

    /** 开局前显示的那一块（可能是 null = 本来就没显示）。等待期恢复到它。 */
    private static Objective restoreTo;

    /** "局内又被设起来"这类日志每局只打一次，免得刷屏。 */
    private static boolean reHiddenLogged;

    /**
     * 本局是否已经"收尾还原"过。
     *
     * <p>宿主收尾是<b>一次性同步流程</b>（{@code GameUtils#finalizeGame}：{@code OnGameEnd} 在 1146 行、
     * 状态落回 {@code INACTIVE} 在 1189 行），所以正常情况下下一拍就看到"局已结束"。
     * 但万一将来宿主把状态落回挪到异步／延迟，这里就不会在"刚还原完"又被误判成局内而重新藏起来。</p>
     */
    private static boolean restoredThisRound;

    private SidebarControl() {
    }

    /** 由 {@code MozzarellaMod#onInitialize} 调用。 */
    public static void register() {
        OnGameStarted.EVENT.register(SidebarControl::onGameStarted);
        OnGameEnd.EVENT.register((level, game) -> restore(level == null ? null : level.getServer()));
        ServerTickEvents.END_SERVER_TICK.register(SidebarControl::tick);
    }

    private static void onGameStarted(ServerLevel level) {
        MinecraftServer server = level == null ? null : level.getServer();
        if (server != null) {
            hide(server, "round start");
        }
    }

    // ==================== 隐藏 / 恢复 ====================

    /** 藏起侧栏：记住"原来是哪一块"，然后把槽位置空。 */
    private static void hide(MinecraftServer server, String why) {
        Scoreboard scoreboard = server.getScoreboard();
        Objective current = scoreboard.getDisplayObjective(SLOT);
        restoreTo = current;                 // 每局都重新记：包括 null（本来就没显示）
        if (current != null) {
            scoreboard.setDisplayObjective(SLOT, null);
        }
        hidden = true;
        reHiddenLogged = false;
        restoredThisRound = false;
        MozzarellaMod.LOGGER.info("Sidebar: hidden at {} (was {})", why, describe(current));
    }

    /**
     * 把侧栏放回去（等待期开始）。
     *
     * <p>如果这一刻已经有一块在显示（宿主 / 地图在结束时自己设了新的）→ <b>以它为准</b>，
     * 我们只把状态收回来；否则把开局记下的那一块放回去。</p>
     */
    private static void restore(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Scoreboard scoreboard = server.getScoreboard();
        Objective current = scoreboard.getDisplayObjective(SLOT);
        restoredThisRound = true;
        if (current != null) {
            hidden = false;
            MozzarellaMod.LOGGER.info("Sidebar: restored at round end (host already displayed {})",
                    describe(current));
            return;
        }
        if (restoreTo != null) {
            scoreboard.setDisplayObjective(SLOT, restoreTo);
        }
        hidden = false;
        MozzarellaMod.LOGGER.info("Sidebar: restored at round end ({})", describe(restoreTo));
    }

    // ==================== 每刻兜底 ====================

    private static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(server.overworld());
        boolean running = game != null && game.isRunning();
        if (!running) {
            restoredThisRound = false;       // 新一局开始前把"已收尾"标记复位
            if (hidden) {
                restore(server);             // 没收到 OnGameEnd 的兜底（例如对局被强停）
            }
            return;
        }
        if (restoredThisRound) {
            // 已经收尾还原过，而宿主的状态还没落回"非局内"——本局不再插手，免得刚显示又被藏
            return;
        }
        if (!hidden) {
            // 服务器中途重开 / 我们没看到开局那一刻：按状态补隐藏
            hide(server, "round running (catch-up)");
            return;
        }
        // 局内保持隐藏：又被谁设起来就再压一次（日志每局一次）
        Scoreboard scoreboard = server.getScoreboard();
        if (scoreboard.getDisplayObjective(SLOT) != null) {
            scoreboard.setDisplayObjective(SLOT, null);
            if (!reHiddenLogged) {
                reHiddenLogged = true;
                MozzarellaMod.LOGGER.info(
                        "Sidebar: re-hidden during round (something displayed it again)");
            }
        }
    }

    private static String describe(Objective objective) {
        return objective == null ? "none" : objective.getName();
    }
}
