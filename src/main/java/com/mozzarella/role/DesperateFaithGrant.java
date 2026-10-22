package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.noellesroles.role.TraitorAndModifiers;

/**
 * 第 170 项（用户 2026/9/30）：<b>绝境信徒</b>的主动发放。
 *
 * <p>宿主自己那个 {@code noellesroles:desperate_faith} 修饰符是<b>随机刷</b>的（默认概率 1800‰），
 * 效果是"成为唯一杀手时给钱 + 永久急迫/速度"。这条需求是给它补一条<b>可以预料</b>的获得路径：</p>
 *
 * <p><b>第 255 项（用户 10/2 定稿口径）三条判据</b>：</p>
 *
 * <ul>
 *   <li>杀手方阵营存活人数 <b>== 1</b>：{@code isKiller() && !isNeutrals() && !isNeutralForKiller()}
 *       （纯杀手阵营，不含中立与"杀手方中立"；义警也不算）；</li>
 *   <li>好人方存活人数 <b>≥ {@code desperateFaithGoodThreshold}</b>（默认 8）：
 *       {@code isInnocent() || isVigilanteTeam()}（平民 + 警长 / 义警）；</li>
 *   <li>本局<b>剩余</b>的游戏时间 ≤ {@code desperateFaithMaxRemainingSeconds}（默认 300 秒 = 5 分钟）
 *       ——读宿主 {@code SREGameTimeComponent#getTime()}（剩余刻数）。
 *       第 255 项一度按"已进行时间"实现过，用户 10/2 复核后更正："的确是剩不到5分钟，原本是对的"。</li>
 * </ul>
 * <p>三条都按"局内存活"过滤（{@code GameUtils.isPlayerAliveAndSurvival}）。
 * 满足就给那位最后一人发一个【绝境信徒】（他已经有了就不重复发）。效果本身完全沿用宿主那一套，
 * 我们只负责"发"这一步——所以 {@code /tmm:config} 里那个刷新概率、以及宿主的触发逻辑都不用动。</p>
 *
 * <p>同一局对同一个人只发一次（{@code GRANTED}），开局/结算清零。</p>
 *
 * <p>第 228 项（用户 10/1）：判定有两处触发——每秒轮询作兜底，以及
 * {@code ServerLivingEntityEvents.AFTER_DEATH}（玩家死亡后<b>立刻</b>判一次，注册在
 * {@code MozzarellaMod} 的 INIT 里）。本整合的杀手常常在<b>同一秒成批死亡</b>（3→0），
 * 只靠每秒轮询几乎采样不到"只剩最后一人"的那一刻。</p>
 */
public final class DesperateFaithGrant {

    /** 第 228 项（用户 10/1）：诊断行的间隔（30 秒一行，别每 tick 刷屏）。 */
    private static final int DIAG_INTERVAL_TICKS = 600;

    /** 本局已经发过的人（避免反复 addModifier 触发事件/同步）。 */
    private static final Set<UUID> GRANTED = new HashSet<>();

    /** 第 228 项（用户 10/1）：本局警告过的人——判空分支原先静默跳过，现在只警告一次，避免每秒刷屏。 */
    private static final Set<UUID> warned = new HashSet<>();

    /** 第 228 项（用户 10/1）：本局的异常告警只打一次。 */
    private static boolean warnedFailure;

    private DesperateFaithGrant() {
    }

    public static void serverTick(MinecraftServer server) {
        if (server == null || server.getTickCount() % 20 != 0) {
            return; // 每秒查一次就够
        }
        // 第 228 项（用户 10/1）：每 30 秒 INFO 一行观测值，好让下一局看出到底卡在哪个条件
        tryGrant(server, server.getTickCount() % DIAG_INTERVAL_TICKS == 0);
    }

    /**
     * 第 228 项（用户 10/1）：玩家死亡后<b>立刻</b>判定一次（轮询之外的那一条触发）。
     *
     * <p>⚠️ <b>第 265 项顺带发现（用户 10/2）：这条路在正常对局里根本不会触发。</b>
     * 宿主 {@code GameMode#killPlayer} 把受害者切成旁观者、再发 {@code OnPlayerDeath} 事件，
     * <b>从不真正杀死实体</b>（StarRailExpress-master 的 GameMode.java:686-810），
     * 所以 Fabric 的 {@code ServerLivingEntityEvents.AFTER_DEATH} 收不到玩家死亡——
     * 真正管用的是主机那条 {@link #onHostDeath(ServerPlayer)}（注册在
     * {@code MozzarellaMod#registerDesperateFaithGrant()}）。这里保留作兜底
     * （绕过宿主流程的死亡，比如调试指令），只关心玩家死亡：杀手或好人死亡都会改变
     * "好人人数 / 杀手人数"这两个观测值。</p>
     */
    public static void afterPlayerDeath(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer dead)) {
            return; // 怪物死亡不影响杀手人数与好人人数
        }
        tryGrant(dead.serverLevel().getServer(), true);
    }

    /**
     * 宿主 {@code OnPlayerDeath} 这条路（第 265 项）：<b>正常对局里只有它会触发</b>——
     * 玩家被刀、被枪、被陷阱、掉虚空，最终都走宿主的 {@code GameUtils.killPlayer} →
     * {@code GameMode#killPlayer}，那里只切旁观 + 发这个事件。
     *
     * <p>为什么必须"立刻"判：杀手常在同一秒成批死亡，每秒轮询几乎抓不到
     * "只剩最后一人"的那一刻。</p>
     */
    public static void onHostDeath(ServerPlayer dead) {
        if (dead == null) {
            return;
        }
        tryGrant(dead.serverLevel().getServer(), true);
    }

    /**
     * 判定并发放（轮询与死亡事件都走这里）。
     *
     * @param force {@code true} 时无条件 INFO 一行观测值（死亡事件路径，以及每 30 秒的那个轮询点）；
     *              {@code false} 时只在真正发放时打日志
     */
    private static void tryGrant(MinecraftServer server, boolean force) {
        if (server == null) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!cfg.desperateFaithGrantEnabled) {
            return;
        }
        try {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(server.overworld());
            if (game == null || !game.isRunning()) {
                return;
            }
            SREGameTimeComponent clock = SREGameTimeComponent.KEY.get(server.overworld());
            boolean hasTime = clock != null && clock.hasTime();
            // 第 255 项（用户 10/2 复核后更正）：时间条件是"**剩余**游戏时间 ≤ N 秒"，读宿主
            // SREGameTimeComponent#getTime()（剩余刻数）。原先按"已进行时间"实现是理解反了，
            // 用户明确"的确是剩不到5分钟，原本是对的"，故回退成剩余时间口径。
            int good = 0;
            List<ServerPlayer> killers = new ArrayList<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                    continue;
                }
                SRERole role = game.getRole(player);
                if (role == null) {
                    continue;
                }
                // 第 255 项（用户 10/2 定稿口径）：
                //   杀手方 = 杀手阵营，且**非中立、非杀手方中立**（isKiller() && !isNeutrals() && !isNeutralForKiller()）
                //   ——原来用的是宿主"唯一杀手"那套 canUseKiller() && !isInnocent()，会把义警/杀手中立也算进来（口径偏大），
                //   现在按用户给的三条来；叛徒（traitor）本来就是"杀手方中立"，所以不再需要那条特判。
                //   好人方 = 平民阵营 + 警长/义警阵营（isInnocent() || isVigilanteTeam()）。
                if (isKillerSide(role)) {
                    killers.add(player);
                } else if (isGoodSide(role)) {
                    good++;
                }
            }
            int threshold = Math.max(0, cfg.desperateFaithGoodThreshold);
            long limitTicks = Math.max(0, cfg.desperateFaithMaxRemainingSeconds) * 20L;
            boolean timeOk = hasTime && clock.getTime() <= limitTicks;
            if (force) {
                MozzarellaMod.LOGGER.info(
                        "desperate_faith check: good={} killers={} remaining={}s timeOk={} killerNames=[{}]",
                        good, killers.size(), hasTime ? clock.getTime() / 20 : -1,
                        timeOk, killerNames(killers));
            }
            if (good < threshold || killers.size() != 1 || !timeOk) {
                return;
            }
            ServerPlayer last = killers.get(0);
            if (GRANTED.contains(last.getUUID())) {
                return;
            }
            WorldModifierComponent mods = WorldModifierComponent.KEY.get(server.overworld());
            if (mods == null || TraitorAndModifiers.DESPERATE_FAITH == null) {
                // 第 228 项（用户 10/1）：这里原先静默 return，而 GRANTED 早就标记过了 → 整局不再重试；
                // 现在只警告（每人一次）且不标记，下一拍还会再试。
                warnOnce(last, "WorldModifierComponent / DESPERATE_FAITH unavailable");
                return;
            }
            if (mods.isModifier(last, TraitorAndModifiers.DESPERATE_FAITH)) {
                GRANTED.add(last.getUUID()); // 宿主那份随机刷新已经给他了，不用再发
                return;
            }
            mods.addModifier(last, TraitorAndModifiers.DESPERATE_FAITH, true);
            // 第 228 项（用户 10/1）：标记"已发过"必须在 addModifier **成功之后**——原来先标记再判空，
            // 组件取不到时就被永久标记，整局不再重试（这正是"从来没发放过"的一条路径）。
            GRANTED.add(last.getUUID());
            // 第 194 项（用户 10/1）：不再自己发提示——宿主在修饰符真正生效时会自己提示持有者，
            // 我们那条"是否给予发放提示"的配置项与文案一并删除。
            MozzarellaMod.LOGGER.info("Granted desperate_faith to {} (good={}, killers=1, remaining={}s)",
                    last.getGameProfile().getName(), good, hasTime ? clock.getTime() / 20 : -1);
        } catch (Throwable t) {
            // 宿主改签名/字段都不该把服务器带崩：放弃这一拍，但不能像原来那样只写 debug
            if (!warnedFailure) {
                warnedFailure = true;
                MozzarellaMod.LOGGER.warn(
                        "desperate_faith grant check failed (further failures this round stay silent)", t);
            }
        }
    }

    /**
     * "杀手方阵营"（第 255 项，用户 10/2 定稿口径）：杀手阵营，且<b>非中立、非杀手方中立</b>。
     *
     * <p>与宿主 {@code ModifierEffects} 里那套 {@code canUseKiller() && !isInnocent()} 不同：
     * 那一套会把义警（警长）与"杀手方中立"也算成杀手，人数容易偏大；用户口径要求只数纯杀手阵营。
     * 叛徒（traitor）属于"杀手方中立"，因此这里不需要再单独特判它。</p>
     */
    private static boolean isKillerSide(SRERole role) {
        return role.isKiller() && !role.isNeutrals() && !role.isNeutralForKiller();
    }

    /** "好人方阵营"（第 255 项）：平民阵营 + 警长/义警阵营。 */
    private static boolean isGoodSide(SRERole role) {
        return role.isInnocent() || role.isVigilanteTeam();
    }

    /** 第 228 项（用户 10/1）：诊断用——把当前口径数到的"杀手阵营"名字拼起来，便于核对口径。 */
    private static String killerNames(List<ServerPlayer> killers) {
        StringBuilder sb = new StringBuilder();
        for (ServerPlayer player : killers) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(player.getGameProfile().getName());
        }
        return sb.toString();
    }

    /** 第 228 项（用户 10/1）：同一局对同一个人只警告一次（原来写的是 debug，玩家根本看不到）。 */
    private static void warnOnce(ServerPlayer player, String what) {
        if (!warned.add(player.getUUID())) {
            return;
        }
        MozzarellaMod.LOGGER.warn("desperate_faith grant deferred for {}: {} - will retry",
                player.getGameProfile().getName(), what);
    }

    /** 开局 / 结算清零。 */
    public static void reset(MinecraftServer server) {
        GRANTED.clear();
        warned.clear();
        warnedFailure = false;
    }
}
