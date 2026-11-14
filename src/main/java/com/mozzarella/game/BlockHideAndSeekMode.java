package com.mozzarella.game;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.GameMode;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.SREGameModes;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.role.ModRoles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 【方块躲猫猫】模式（2.8.0）：躲藏方全部是<b>自然精灵</b>（变成方块躲起来），
 * 抓捕方是配置数量的「追踪者」（{@code Wylder}）。
 *
 * <h3>本模式专属规则（用户裁定，别照搬宿主）</h3>
 * <ul>
 *   <li><b>时间耗尽 → 躲藏方获胜</b>。自然精灵原本属杀手阵营，正常规则下享受不到"时间到＝平民赢"，
 *       所以这条只在 {@link #ID} 这个模式下由 {@code AllowGameEnd} 改判；</li>
 *   <li><b>击杀不延长对局时间</b>（原版"击杀加时"在本模式不适用）；</li>
 *   <li>分配：配置项 {@code blockHideSeekSeekers} 决定追踪者数量（默认 1），<b>其余玩家全是自然精灵</b>。</li>
 * </ul>
 *
 * <p>注册方式很轻：{@code SREGameModes.GAME_MODES} 是一张 public 的 HashMap，
 * 把本类实例 put 进去就会出现在宿主的模式选择列表里（显示名走 lang 键
 * {@code gui.sre.vote_flow.mode_name.block_hide_and_seek} 与 {@code hud.sre.tip.gamemode.block_hide_and_seek}）。</p>
 */
public class BlockHideAndSeekMode extends GameMode {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "block_hide_and_seek");

    public BlockHideAndSeekMode() {
        // 第三个参数是最少玩家数：1 名追踪者 + 1 名躲藏方。
        super(ID, defaultTimeTicks(), 2);
    }

    /** 默认时长（刻）：配置项以分钟计，默认 5 分钟。 */
    private static int defaultTimeTicks() {
        return Math.max(1, MozzarellaConfig.get().blockHideSeekMinutes) * 60 * 20;
    }

    @Override
    public void initializeGame(ServerLevel level, SREGameWorldComponent game, List<net.minecraft.server.level.ServerPlayer> players) {
        List<net.minecraft.server.level.ServerPlayer> order = new ArrayList<>(players);
        Collections.shuffle(order, new Random(level.getRandom().nextLong()));

        int seekerCount = Math.max(1, MozzarellaConfig.get().blockHideSeekSeekers);
        seekerCount = Math.min(seekerCount, Math.max(0, order.size() - 1));

        for (int i = 0; i < order.size(); i++) {
            net.minecraft.server.level.ServerPlayer player = order.get(i);
            if (i < seekerCount) {
                game.addRole(player, seekerRole());
            } else {
                game.addRole(player, ModRoles.NATURE_SPIRIT);
            }
            // 2.8.0.17：我们自己分配职业，绕过了宿主"发初始物品"的那一步，所以这里补发。
            giveDefaultItems(game, player);
        }
        // 2.8.0.10：追踪者开局封锁（无法移动 / 致盲 / 无法使用物品）。
        if (!order.isEmpty()) {
            com.mozzarella.role.WylderRole.beginSpawnLock(order.get(0));
        }
        // 2.8.0.12：本模式用自己的一套时间设置，不套用原游戏的时长。
        var clock = io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY.get(level);
        if (clock != null) {
            clock.setTime(defaultTimeTicks());
            clock.sync();
        }

        // 2.8.0.14：开局报幕——和其它模式一样，告诉每个人"你是什么职业、该干什么"。
        // 宿主用的是 AnnounceWelcomePayload(职业 id, 杀手数, 目标数)，直接照发一份。
        int seekers = Math.min(seekerCount, order.size());
        int hiders = Math.max(0, order.size() - seekers);
        for (int i = 0; i < order.size(); i++) {
            net.minecraft.server.level.ServerPlayer player = order.get(i);
            String roleId = (i < seekers ? seekerRole() : ModRoles.NATURE_SPIRIT).identifier().toString();
            try {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new io.wifi.starrailexpress.network.original.AnnounceWelcomePayload(
                                roleId, seekers, hiders));
            } catch (Throwable t) {
                com.mozzarella.MozzarellaMod.LOGGER.warn("[BlockHideSeek] 报幕发送失败: {}", t.toString());
            }
        }
    }

    /** 本模式没有会议（躲猫猫不投票）。 */
    @Override
    public boolean canHaveMeeting() {
        return false;
    }

    /**
     * 2.8.0.12：<b>本模式不套用原游戏的安全时间</b>（用户裁定）。
     *
     * <p>躲猫猫开局就要跑，不需要"安全时间"那套开局白给时间。</p>
     */
    @Override
    public boolean hasSafeTime() {
        return false;
    }

    /** 2.8.0.12：本模式击杀<b>不</b>延长对局时间。 */
    @Override
    public void addKillRewardTime(io.wifi.starrailexpress.cca.SREGameTimeComponent clock) {
        // 故意留空：用户要求"击杀不加时"
    }

    /** 2.8.0.12：同上，显式拒绝给击杀者加时。 */
    @Override
    public boolean shouldRewardKillerTime(SREGameWorldComponent game, net.minecraft.world.entity.player.Player killer,
            net.minecraft.world.entity.player.Player victim, ResourceLocation reason, boolean sameTeam,
            boolean isKiller) {
        return false;
    }

    /**
     * 谁算"赢"。
     *
     * <p>本模式的判据就是：<b>躲藏方（自然精灵）赢</b>——时间耗尽由 {@code AllowGameEnd} 改判成
     * {@code PASSENGERS}，这里对躲藏方返回 true；抓捕方（追踪者）只有在躲藏方全灭时才算赢，
     * 那种情况由宿主的"全灭"流程处理，这里不额外宣称。</p>
     */
    @Override
    public boolean isPlayerWinning(ServerLevel level, net.minecraft.server.level.ServerPlayer player,
            SRERole role, io.wifi.starrailexpress.cca.SREGameRoundEndComponent roundEnd,
            SREGameWorldComponent game) {
        return role != null && ModRoles.NATURE_SPIRIT_ID.equals(role.identifier());
    }

    /**
     * 抓捕方用的职业。
     *
     * <p><b>2.8.0 现状</b>：追踪者（Wylder）还没落地，先借用我们自己的小骑士三四当抓捕方
     * （它本身就有第六感与近战能力）；Wylder 完成后这里换成它。</p>
     */
    private static SRERole seekerRole() {
        return MozzarellaMod.wylderRoleInstance != null
                ? MozzarellaMod.wylderRoleInstance
                : MozzarellaMod.sanSiRoleInstance;
    }

    /** 把该角色 {@code getDefaultItems()} 里的东西塞进玩家背包。 */
    @SuppressWarnings("unchecked")
    private static void giveDefaultItems(SREGameWorldComponent game, net.minecraft.server.level.ServerPlayer player) {
        SRERole role = game.getRole(player);
        if (role == null) {
            return;
        }
        try {
            List<net.minecraft.world.item.ItemStack> items = role.getDefaultItems();
            if (items == null) {
                return;
            }
            for (net.minecraft.world.item.ItemStack stack : items) {
                if (stack != null && !stack.isEmpty()) {
                    player.getInventory().add(stack.copy());
                }
            }
        } catch (Throwable t) {
            com.mozzarella.MozzarellaMod.LOGGER.warn("[BlockHideSeek] 初始物品发放失败: {}", t.toString());
        }
    }

    /**
     * 2.8.0.22：时间归零由我们自己结算。
     *
     * <p>实测确认：本模式下时间跑到 0 时宿主<b>压根不会</b>发 {@code AllowGameEnd}（日志里没有那行），
     * 所以"时间耗尽 = 躲藏方胜"这条必须自己触发：时间到 0 就把所有人判给躲藏方，
     * 再调 {@code GameUtils.stopGame(level)} 收场。</p>
     */
    @Override
    public void tickServerGameLoop(ServerLevel level, SREGameWorldComponent game) {
        super.tickServerGameLoop(level, game);
        if (!isActive(game)) {
            return;
        }
        var clock = io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY.get(level);
        // 2.8.4（bug1）：场上没有存活的自然精灵 → 追踪者阵营获胜。
        int aliveHiders = 0;
        java.util.List<net.minecraft.server.level.ServerPlayer> seekersNow = new java.util.ArrayList<>();
        for (net.minecraft.server.level.ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            var role = game.getRole(sp);
            if (role == null) {
                continue;
            }
            if (ModRoles.NATURE_SPIRIT_ID.equals(role.identifier())) {
                if (GameUtils.isPlayerAliveAndSurvival(sp)) {
                    aliveHiders++;
                }
            } else if (com.mozzarella.role.WylderRole.ID.equals(role.identifier())) {
                seekersNow.add(sp);
            }
        }
        if (aliveHiders == 0 && !seekersNow.isEmpty()) {
            try {
                var roundEnd = io.wifi.starrailexpress.cca.SREGameRoundEndComponent.KEY.get(level);
                if (roundEnd != null) {
                    roundEnd.setRoundEndData(seekersNow, GameUtils.WinStatus.KILLERS);
                    roundEnd.sync();
                }
                GameUtils.stopGame(level);
            } catch (Throwable t) {
                com.mozzarella.MozzarellaMod.LOGGER.warn("[BlockHideSeek] 追踪者获胜结算失败: {}", t.toString());
            }
            return;
        }
        if (clock == null || clock.getTime() > 0) {
            return;
        }
        try {
            var roundEnd = io.wifi.starrailexpress.cca.SREGameRoundEndComponent.KEY.get(level);
            if (roundEnd != null) {
                java.util.List<net.minecraft.server.level.ServerPlayer> hiders = new java.util.ArrayList<>();
                for (net.minecraft.server.level.ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                    var role = game.getRole(player);
                    if (role != null && ModRoles.NATURE_SPIRIT_ID.equals(role.identifier())) {
                        hiders.add(player);
                    }
                }
                roundEnd.setRoundEndData(hiders, GameUtils.WinStatus.PASSENGERS);
                // 2.8.0.34：setRoundEndData 只登记赢家，输方（追踪者/警长阵营）不进结算列表。
                // 用 setPlayerWin 把所有玩家都登记一遍：躲藏方 true，其余 false，这样结算里不会漏人。
                java.util.Set<java.util.UUID> winnerIds = new java.util.HashSet<>();
                for (var player : hiders) {
                    winnerIds.add(player.getUUID());
                }
                for (net.minecraft.server.level.ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                    roundEnd.setPlayerWin(sp.getUUID(), winnerIds.contains(sp.getUUID()));
                }
                // 2.8.0.34：setRoundEndData 只登记"赢家"，输的一方（含追踪者/警长阵营）不会出现在结算里。
                // 这里把所有没被登记进去的玩家补成 hasWin=false，让结算界面能把所有人列出来。
                for (net.minecraft.server.level.ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                    boolean listed = false;
                    for (var data : roundEnd.players) {
                        if (data.player() != null && data.player().getId().equals(sp.getUUID())) {
                            listed = true;
                            break;
                        }
                    }
                    if (!listed) {
                    }
                }
                // 2.8.0.28：结算标题显示"自然精灵获胜"，而不是"平民阵营获胜"。
                roundEnd.CustomWinnerTitle = net.minecraft.network.chat.Component
                        .translatable("message.mozzarella.block_hide_seek.hiders_win")
                        .withStyle(net.minecraft.ChatFormatting.AQUA);
                roundEnd.CustomWinnerSubtitle = net.minecraft.network.chat.Component.empty();
                roundEnd.CustomWinnerID = "mozzarella:block_hide_and_seek_hiders";
                roundEnd.CustomWinnerColor = 0x9EB0D1;
                roundEnd.sync();
            }
            GameUtils.stopGame(level);
        } catch (Throwable t) {
            com.mozzarella.MozzarellaMod.LOGGER.warn("[BlockHideSeek] 时间到结算失败: {}", t.toString());
        }
    }

    /** 当前对局还有没有活着的追踪者。 */
    public static boolean anySeekerAlive(ServerLevel level) {
        for (net.minecraft.server.level.ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (com.mozzarella.role.WylderRole.isWylder(player)
                    && GameUtils.isPlayerAliveAndSurvival(player)) {
                return true;
            }
        }
        return false;
    }

    /** 当前对局是不是本模式。 */
    public static boolean isActive(SREGameWorldComponent game) {
        return game != null && game.gameMode != null && ID.equals(game.gameMode.identifier);
    }

    /** 注册进宿主模式表，并挂"时间到＝躲藏方赢"的判定。 */
    public static void register() {
        if (!SREGameModes.GAME_MODES.containsKey(ID)) {
            SREGameModes.GAME_MODES.put(ID, new BlockHideAndSeekMode());
        }
        io.wifi.starrailexpress.event.AllowGameEnd.EVENT_END.register((level, status, forced) -> {
            SREGameWorldComponent game = level == null ? null : SREGameWorldComponent.KEY.get(level);
            if (!isActive(game)) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            // 2.8.0.21 诊断：把真实结束状态打出来，"时间到 0 却不结算"到底是没触发还是判据没生效
            com.mozzarella.MozzarellaMod.LOGGER.info("[BlockHideSeek] game end status={} seekersAlive={}",
                    status, anySeekerAlive(level));
            // 只有"时间耗尽"改判成躲藏方胜；其余结束方式（躲藏方/抓捕方被全灭等）照宿主判定，
            // 不要在这里抢着改写，否则"全歼躲藏方"也会被误判成躲藏方赢。
            if (status == GameUtils.WinStatus.TIME) {
                return GameUtils.WinStatus.PASSENGERS;
            }
            // 2.8.0.16：场上不存在存活的追踪者 → 自然精灵全员获胜。
            if (!anySeekerAlive(level)) {
                return GameUtils.WinStatus.PASSENGERS;
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });
    }
}
