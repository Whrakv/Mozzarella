package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import org.agmas.noellesroles.commands.BroadcastCommand;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * 命运少女被动【幸运点】的逐 tick 监测，以及【宿命回响】的连锁死亡结算。
 *
 * <p>【幸运点】——每个与"6"有关的事件在本局<b>首次达成</b>时边沿触发一次（防抖标记见
 * {@link HaiqingState}）。五个节点<b>统一</b>为命运少女的私有收益，金额取配置
 * {@link MozzarellaConfig#haiqingLuckyCoinMin}~{@link MozzarellaConfig#haiqingLuckyCoinMax}
 * 之间的 5 的倍数（见 {@link #rollLuckyCoin}，随机结果对同时在场者一致）：</p>
 * <ol>
 *   <li>剩余 6 分钟 → 命运少女 +随机金币（{@code luckyTimeGiven}）；</li>
 *   <li>已进行 6 分钟 → 命运少女 +随机金币（{@code luckyElapsedGiven}）；</li>
 *   <li>死亡 6 人 → 命运少女 +随机金币（{@code luckySixDeadDone}）；</li>
 *   <li>存活剩 6 人 → 命运少女 +随机金币（{@code luckySixAliveDone}）；</li>
 *   <li>仍处于【命运创伤】的存活者 6 人 → 命运少女 +随机金币（{@code luckySixTraumaDone}）。</li>
 * </ol>
 * <p>全部以"场上存在命运少女"为前提。节点一律是命运少女的私有收益，<b>不再发任何全场通报</b>，
 * 只给在场命运少女发一条 actionbar 收益提醒（{@link #remindMaidens}）；{@link #announceBroadcast}
 * 因此暂时没有调用点（处理口径对照 {@link #remindKillers}），保留以备后续节点需要全场可见的提示。</p>
 *
 * <p>主动技能形态升级——<b>杀手阵营只剩命运少女自己</b>时（{@link #isLastKillerStanding}）
 * 解锁一次无护盾疯魔，技能从【宿命回响】变为【宿命终结】（名称由客户端 mixin 切换 key）。
 * 该条件 1.6.13.0 起取代原先的"存活剩 6 人"解锁。</p>
 *
 * <p>连锁死亡——任一被标记玩家死亡时，其余被标记玩家一并死亡；每有一名被标记玩家死亡，
 * 当前命运少女获得 {@link MozzarellaConfig#haiqingChainKillCoin} 金币；同时按
 * {@link HaiqingTransfer#grantGuidance} 给在场每位命运少女补发一张【命运的指引】。
 * 用 {@link HaiqingState#resolvingChainDeath} 做重入守卫，并在处死前先移除其标记，双重避免递归。</p>
 */
public final class HaiqingLuckyPoints {

    /** 连锁死亡的死因（验尸显示 lang 键 {@code death_reason.mozzarella.destiny_echo}=命运的回响）。 */
    private static final net.minecraft.resources.ResourceLocation DESTINY_ECHO_DEATH =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    com.mozzarella.MozzarellaMod.MOD_ID, "destiny_echo");

    private static final int SIX = 6;
    /** 6 分钟的局内时间（tick）：剩余方向的判据用它，已进行方向的判据同样用它。 */
    private static final int SIX_MIN_TICKS = 6 * 60 * 20;

    /** 注册时记录的命运少女 SRERole 实例（用于 getAllWithRole / 判定当前少女）。 */
    private static SRERole haiqingRole;

    /** 是否检测到有对局在运行（用于对局开始时重置 {@link HaiqingState}）。 */
    private static boolean gameRunning = false;

    private HaiqingLuckyPoints() {
    }

    public static void register(SRERole role) {
        haiqingRole = role;
        ServerTickEvents.END_SERVER_TICK.register(HaiqingLuckyPoints::onServerTick);
        OnPlayerDeathWithKiller.EVENT.register(HaiqingLuckyPoints::onPlayerDeath);
    }

    // ==================== 每 tick 监测 ====================

    private static void onServerTick(MinecraftServer server) {
        ServerLevel gameLevel = findRunningGameLevel(server);
        boolean running = gameLevel != null;
        if (running && !gameRunning) {
            HaiqingState.get().reset(); // 新对局开始
        }
        gameRunning = running;
        if (!running) {
            return;
        }
        process(server, gameLevel);
    }

    private static ServerLevel findRunningGameLevel(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (SREGameWorldComponent.KEY.get(level).isRunning()) {
                return level;
            }
        }
        return null;
    }

    private static void process(MinecraftServer server, ServerLevel gameLevel) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(gameLevel);
        HaiqingState state = HaiqingState.get();
        MozzarellaConfig config = MozzarellaConfig.get();

        // 汇总角色持有者的存活/死亡与命运少女是否在场。
        List<ServerPlayer> roleHolders = new ArrayList<>();
        int aliveCount = 0;
        boolean maidenExists = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            SRERole role = game.getRole(p);
            if (role == null) {
                continue;
            }
            roleHolders.add(p);
            boolean alive = GameUtils.isPlayerAliveAndSurvival(p);
            if (alive) {
                aliveCount++;
            }
            if (alive && isMaidenRole(role)) {
                maidenExists = true;
            }
        }
        int deadCount = roleHolders.size() - aliveCount;

        // 标记倒计时：到点通知被标记者。
        tickMarkReveal(server, state);

        // Bug 命运少女-1（1.12.2.24）：开局 HUD 要显示「宿命回响 ×1」。此前 refreshHud 只在
        // 用技能/互换/解锁疯魔时触发，开局没人触发——宿主 HUD 按定义默认值（maxCharges=0）
        // 不渲染次数。这里每 20 tick 对在场命运少女轮询一次（refreshHud 幂等，数值一致不重复
        // sync），角色分配早于首个 20 tick 循环即会推上 ×1；疯魔形态下同时把共享冷却推给 HUD。
        if (server.getTickCount() % 20 == 0) {
            forEachAliveMaiden(server, game, com.mozzarella.skill.DestinyEchoSkill::refreshHud);
        }

        if (!maidenExists) {
            return;
        }

        // 局内时间统一取自宿主的 SREGameTimeComponent（与下面各节点同一套来源，不另造时钟）。
        SREGameTimeComponent clock = SREGameTimeComponent.KEY.get(gameLevel);

        // 事件 1：剩余时间 = 6 分钟 → 命运少女 +随机金币（20~60 的 5 的倍数）
        if (!state.luckyTimeGiven) {
            int remaining = clock.getTime();
            if (remaining > 0 && remaining <= SIX_MIN_TICKS) {
                state.luckyTimeGiven = true;
                int reward = rollLuckyCoin(config);
                forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward));
                // 加钱是命运少女的私有收益，不全场通报；走 actionbar（物品栏上方）
                remindMaidens(server, game, "message.mozzarella.haiqing.lucky_time", reward);
            }
        }

        // 事件 2（1.6.13.0 新增）：本局"已进行" 6 分钟 → 命运少女 +随机金币
        // "已进行时长"用同一份 SREGameTimeComponent 的 getTicksFromGameStart()——它是开局
        // reset() 归零后累计的刻，等价于官方口径的局内经过时间。不写成 resetTime - getTime()
        // 反推：一旦宿主加入"击杀加时"（新版 SRE 的 addKillRewardTime 会回填 time），反推值
        // 会被加时抬高、把经过时间算小。hasTime() 兜底，避免计时器尚未开动（time==0）时拿
        // 上一局残留的累计刻误判为"已进行 6 分钟"。
        if (!state.luckyElapsedGiven && clock.hasTime()
                && clock.getTicksFromGameStart() >= SIX_MIN_TICKS) {
            state.luckyElapsedGiven = true;
            int reward = rollLuckyCoin(config);
            forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward));
            // 同为私有收益，只走 actionbar
            remindMaidens(server, game, "message.mozzarella.haiqing.lucky_elapsed", reward);
        }

        // 事件 3：死亡玩家 = 6 人 → 命运少女 +随机金币
        // 收款人是命运少女本人（各"6"节点统一为少女的私有收益），提醒随之走 remindMaidens。
        if (!state.luckySixDeadDone && deadCount >= SIX) {
            state.luckySixDeadDone = true;
            int reward = rollLuckyCoin(config);
            forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward));
            remindMaidens(server, game, "message.mozzarella.haiqing.lucky_dead", reward);
        }

        // 事件 4：存活玩家仅剩 6 人 → 命运少女 +随机金币（不发全场通报）
        // （1.6.13.0 前此节点还给 state.unlockFrenzy()；解锁条件已改为"杀手阵营只剩命运少女自己"，
        //  见本方法末尾的判定，故本节点不再负责解锁。）
        if (!state.luckySixAliveDone && aliveCount > 0 && aliveCount <= SIX) {
            state.luckySixAliveDone = true;
            int reward = rollLuckyCoin(config);
            forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward));
            // 只保留给钱与对命运少女的 actionbar 提醒
            remindMaidens(server, game, "message.mozzarella.haiqing.lucky_alive", reward);
        }

        // 事件 5（1.6.13.0 新增）：仍处于【命运创伤】的存活玩家 = 6 人 → 命运少女 +随机金币
        // 名单用 HaiqingTrauma.all()（创伤者集合），但只数"还活着"的：死者由
        // HaiqingTrauma.serverTick / onPlayerDeath 清理，可能存在同 tick 的时间差。
        if (!state.luckySixTraumaDone && traumatizedAliveCount(server) >= SIX) {
            state.luckySixTraumaDone = true;
            int reward = rollLuckyCoin(config);
            forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward));
            remindMaidens(server, game, "message.mozzarella.haiqing.lucky_trauma", reward);
        }

        // 主动技能升级为【宿命终结】：杀手阵营只剩命运少女自己（见 isLastKillerStanding）。
        // 解锁是单向的（HaiqingState 只有 unlockFrenzy，没有锁定方法），故用 isFrenzyUnlocked()
        // 做 false→true 的边沿判断：只在解锁的这一刻刷一次技能 HUD，之后每 20 tick 的轮询会持续兜住。
        if (!state.isFrenzyUnlocked() && isLastKillerStanding(server, game)) {
            state.unlockFrenzy();
            // 形态从"宿命回响"切到"疯魔"，立刻刷新在场命运少女的技能 HUD。
            forEachAliveMaiden(server, game, com.mozzarella.skill.DestinyEchoSkill::refreshHud);
        }
    }

    private static void tickMarkReveal(MinecraftServer server, HaiqingState state) {
        for (var entry : state.marks().entrySet()) {
            HaiqingState.MarkInfo info = entry.getValue();
            if (info.revealed) {
                continue;
            }
            if (info.revealCountdownTicks > 0) {
                info.revealCountdownTicks--;
                continue;
            }
            info.revealed = true;
            ServerPlayer marked = server.getPlayerList().getPlayer(entry.getKey());
            if (marked != null) {
                // actionbar：被标记者是存活玩家，看不到聊天栏
                marked.displayClientMessage(
                        Component.translatable("message.mozzarella.haiqing.you_are_marked")
                                .withStyle(ChatFormatting.LIGHT_PURPLE),
                        true);
            }
        }
    }

    // ==================== 连锁死亡 ====================

    private static void onPlayerDeath(Player victim, Player killer, net.minecraft.resources.ResourceLocation reason) {
        HaiqingState state = HaiqingState.get();
        if (!state.isMarked(victim.getUUID())) {
            return;
        }

        // 【宿命回响】者死亡 → 给在场每位命运少女补发一张【命运的指引】（1.6.13.0 新增）。
        // 复用 HaiqingTransfer.grantGuidance：它内部已判"背包里已有一张就不给"，并自带提示与音效，
        // 所以这里不必自己写发物品逻辑、也不必自己去重。放在重入守卫"之前"，让连锁死亡里被一并
        // 处死的其他被标记者也各自覆盖到；正因为它幂等，一次连锁最多只补发一张，不会刷屏。
        if (victim.level() instanceof ServerLevel guidanceLevel && guidanceLevel.getServer() != null) {
            forEachAliveMaiden(guidanceLevel.getServer(),
                    SREGameWorldComponent.KEY.get(guidanceLevel),
                    HaiqingTransfer::grantGuidance);
        }

        if (state.resolvingChainDeath) {
            state.removeMark(victim.getUUID());
            if (victim.level() instanceof ServerLevel lvl) {
                com.mozzarella.skill.DestinyEchoSkill.broadcastMark(
                        lvl.getServer(), victim.getUUID(), false);
            }
            return;
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        MozzarellaConfig config = MozzarellaConfig.get();

        state.resolvingChainDeath = true;
        com.mozzarella.util.KillRewardBatch rewards = new com.mozzarella.util.KillRewardBatch(
                config.haiqingChainKillCoin, 0,
                reward -> { if (reward > 0) forEachAliveMaiden(server, game, maiden -> giveCoins(maiden, reward)); });
        try {
            // 触发者（victim）本身算一名死亡的被标记玩家。
            state.removeMark(victim.getUUID());
            com.mozzarella.skill.DestinyEchoSkill.broadcastMark(server, victim.getUUID(), false);
            rewards.addRequest();
            rewards.settle(new com.mozzarella.util.DeferredKillTracker.Outcome(
                    config.pigBoConvertedDeathRewards || !PigBoConversion.isConverted(victim), 0));

            // 其余被标记且存活者一并处死。
            List<UUID> others = new ArrayList<>(state.marks().keySet());
            for (UUID uuid : others) {
                ServerPlayer mp = server.getPlayerList().getPlayer(uuid);
                state.removeMark(uuid); // 先移除，配合守卫避免递归重复结算
                com.mozzarella.skill.DestinyEchoSkill.broadcastMark(server, uuid, false);
                if (mp != null && GameUtils.isPlayerAliveAndSurvival(mp)) {
                    boolean eligible = config.pigBoConvertedDeathRewards || !PigBoConversion.isConverted(mp);
                    rewards.addRequest();
                    com.mozzarella.util.KillSettlement.request(mp, true, killer, DESTINY_ECHO_DEATH, false,
                            task -> () -> {
                                boolean previous = state.resolvingChainDeath;
                                state.resolvingChainDeath = true;
                                try { task.run(); }
                                finally { state.resolvingChainDeath = previous; }
                            }, outcome -> rewards.settle(new com.mozzarella.util.DeferredKillTracker.Outcome(
                                    eligible && outcome.confirmed(), 0)));
                }
            }
        } finally {
            state.resolvingChainDeath = false;
        }

        // 护盾/免死挡下的目标不算死亡；完整连锁结束后只给仍存活的命运少女发奖。
        rewards.seal();
    }

    // ==================== 工具 ====================

    private static boolean isMaidenRole(SRERole role) {
        return role != null && HaiqingRole.ID.equals(role.getIdentifier());
    }

    /** 仍处于【命运创伤】且<b>存活</b>的玩家数（离线/已死者不计，{@link HaiqingTrauma#all()} 是创伤者名单）。 */
    private static int traumatizedAliveCount(MinecraftServer server) {
        int count = 0;
        for (UUID uuid : HaiqingTrauma.all()) {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p != null && GameUtils.isPlayerAliveAndSurvival(p)) {
                count++;
            }
        }
        return count;
    }

    /**
     * 每个"6"节点发给命运少女的金币：在 {@link MozzarellaConfig#haiqingLuckyCoinMin}~
     * {@link MozzarellaConfig#haiqingLuckyCoinMax} 之间随机取一个 <b>5 的倍数</b>
     * （默认 20~60 → 20/25/…/60）。节点触发时只掷一次，同一次触发里在场所有命运少女拿同样的数额，
     * 这样 actionbar 里回显的数字与到账数额一致。
     *
     * <p>取整规则：下限<b>向上</b>吸附到 5 的倍数、上限<b>向下</b>吸附——需求里的"就近的 5 的倍数"
     * 加上"不低于 min、不高于 max"这两个约束，唯一自洽的取法就是向区间内吸附（如 min=21 时 20 更近
     * 但低于下限，只能取 25；max=59 时 60 更近但高于上限，只能取 55）。max &lt; min 视为配置写反，
     * 按 min 处理；吸附后区间为空（如 min=21、max=23 之间没有任何 5 的倍数）属退化配置，退回 min。</p>
     */
    private static int rollLuckyCoin(MozzarellaConfig config) {
        int min = Math.max(0, config.haiqingLuckyCoinMin);
        int max = Math.max(0, config.haiqingLuckyCoinMax);
        if (max < min) {
            max = min;
        }
        int lo = ((min + 4) / 5) * 5; // ≥ min 的最小 5 的倍数
        int hi = (max / 5) * 5;       // ≤ max 的最大 5 的倍数
        if (lo > hi) {
            return min;
        }
        return lo + 5 * ThreadLocalRandom.current().nextInt((hi - lo) / 5 + 1);
    }

    /**
     * 杀手阵营是否<b>只剩命运少女自己</b>（此时主动技能升级为【宿命终结】）。
     *
     * <p>口径：场上存活、且属于杀手阵营（{@link SREGameWorldComponent#isKillerTeam(Player)}）的玩家里，
     * 除命运少女外再无他人。命运少女自己不计入"他人"（无论她在不在杀手阵营，判据都是"只剩她"），
     * 但必须<b>至少有一位存活命运少女在场</b>——否则"只剩她"无从谈起（例如少女已死、杀手也全灭的
     * 残局不该给谁解锁）。</p>
     */
    private static boolean isLastKillerStanding(MinecraftServer server, SREGameWorldComponent game) {
        boolean aliveMaiden = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (isMaidenRole(game.getRole(p))) {
                aliveMaiden = true;
                continue; // 命运少女自己不算"他人"
            }
            if (game.isKillerTeam(p)) {
                return false; // 场上还有别的杀手阵营存活者
            }
        }
        return aliveMaiden;
    }

    private static void forEachAliveMaiden(MinecraftServer server, SREGameWorldComponent game,
            java.util.function.Consumer<ServerPlayer> action) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            SRERole role = game.getRole(p);
            if (isMaidenRole(role) && GameUtils.isPlayerAliveAndSurvival(p)) {
                action.accept(p);
            }
        }
    }

    private static void giveCoins(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        shop.addToBalance(amount);
        shop.sync();
    }

    /**
     * 全场通报——走宿主的<b>屏幕上方广播</b>（{@link BroadcastCommand#BroadcastMessage}），
     * 带自定义颜色与可选末影龙咆哮。局内存活玩家看不到聊天栏，广播是唯一能送达所有玩家的途径。
     *
     * <p>注意：各"6"节点一律改为命运少女的私有收益后，本方法暂时<b>没有调用点</b>
     * （口径同 {@link #remindKillers}）；保留它是因为后续节点仍可能需要"全场可见"的提示。</p>
     */
    private static void announceBroadcast(MinecraftServer server, String key, ChatFormatting color, boolean dragonRoar) {
        Component msg = Component.translatable(key)
                .withStyle(Style.EMPTY.withColor(color).withBold(true));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            BroadcastCommand.BroadcastMessage(p, msg);
        }
        if (dragonRoar) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.MASTER, 0.8f, 1.0f);
            }
        }
    }

    /** 命运少女主题色 #A0CBF5，与被标记玩家的直觉光辉一致。 */
    private static final int MAIDEN_COLOR = 0xA0CBF5;

    /**
     * 被动【幸运点】触发提醒：每个节点触发时给在场命运少女发一条 actionbar 标题
     * （快捷栏上方，{@code displayClientMessage(msg, true)}），文本取该节点自己的收益 lang 键，
     * 主题色 {@link #MAIDEN_COLOR}。各节点的唯一对外提示就是这一条。
     */
    private static void remindMaidens(MinecraftServer server, SREGameWorldComponent game, String key, int arg) {
        Component msg = Component.translatable(key, arg)
                .withStyle(style -> style.withColor(MAIDEN_COLOR));
        forEachAliveMaiden(server, game, maiden -> {
            maiden.displayClientMessage(msg, true);
            maiden.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6f, 1.2f);
        });
    }

    /**
     * 给全体存活<b>杀手阵营</b>玩家发 actionbar 提醒（物品栏上方）。加钱、解锁技能、以及本该"全场通报"
     * 的内容，对杀手都只能从这里送达——他们看不到聊天栏。
     *
     * <p>注意：1.6.13.0 起"死亡 6 人"节点的收款人改成命运少女本人（提醒随之改走
     * {@link #remindMaidens}），本方法暂时<b>没有调用点</b>；保留它是因为杀手阵营的私有收益提醒
     * 迟早还会用到（例如后续新增的杀手方节点），避免那时再重写一遍。</p>
     */
    private static void remindKillers(MinecraftServer server, SREGameWorldComponent game, String key, int arg) {
        Component msg = Component.translatable(key, arg)
                .withStyle(style -> style.withColor(MAIDEN_COLOR));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (game.isKillerTeam(p) && GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(msg, true);
                p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6f, 1.2f);
            }
        }
    }
}
