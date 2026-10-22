package com.mozzarella.role;

import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.PigBoConvertedPayload;
import com.mozzarella.network.PigBoBlockedKillPayload;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.event.OnKillPlayerTriggered;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.ShouldGiveKillerBalance;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** 大地之鞭的整局转化状态及所有常规击杀的服务端拦截。 */
public final class PigBoConversion {
    private static final Set<UUID> CONVERTED = new HashSet<>();
    private static final Set<UUID> KOBE_SKINS = new HashSet<>();
    /** 非杀手阵营持鞭转化的目标，击杀时仍按原有职业和死亡原因判小脑；客户端按这份名单换 Zuri 皮肤。 */
    private static final Set<UUID> PENALTY_CONVERTED = new HashSet<>();
    private static final Map<UUID, BlockedNotice> LAST_BLOCKED_NOTICE = new HashMap<>();

    private record BlockedNotice(UUID target, long gameTime) {}

    private PigBoConversion() {}

    public static void register() {
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clear(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clear(level.getServer()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ServerPlayNetworking.send(handler.player, snapshot()));

        // 宿主在护盾、职业免死与最终死亡入口之前统一发出此事件。
        OnKillPlayerTriggered.EVENT.register((victim, spawnBody, killer, reason, forceDeath) -> {
            if (killer instanceof ServerPlayer attacker && victim instanceof ServerPlayer target
                    && shouldBlock(attacker, target)) {
                notifyBlockedKill(attacker, target);
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });
        AllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (killer instanceof ServerPlayer attacker && victim instanceof ServerPlayer target
                    && shouldBlock(attacker, target)) {
                notifyBlockedKill(attacker, target);
                return false;
            }
            return true;
        });
        // 宿主先决定好人枪是否掉落，再进入统一击杀入口。掉枪还会把射手理智设为 0：
        // 限制生效而无法击杀普通目标，以及合法击杀被转化者，都不应触发这两项惩罚。
        AllowShootRevolverDrop.EVENT.register((shooter, victim) -> {
            if (!(shooter instanceof ServerPlayer attacker) || !(victim instanceof ServerPlayer target))
                return TrueFalseResult.PASS;
            if (shouldBlock(attacker, target)) {
                notifyBlockedKill(attacker, target);
                return TrueFalseResult.FALSE;
            }
            return isCivilianOrSheriff(attacker) && isConverted(target)
                    && !keepsXiaonao(target.getUUID())
                    ? TrueFalseResult.FALSE : TrueFalseResult.PASS;
        });
        ShouldGiveKillerBalance.EVENT.register((victim, killer, reason) ->
                isConverted(victim) || PigBoAttack.WHIP_DEATH.equals(reason)
                        ? TrueFalseResult.FALSE : TrueFalseResult.PASS);

        // 击杀「那个」的武器冷却返还：只有不是用大地之鞭下的手才算（见 onPlayerDeathWithKiller）。
        OnPlayerDeathWithKiller.EVENT.register(PigBoConversion::onPlayerDeathWithKiller);
    }

    /**
     * 「那个」被别人做掉时，按配置返还击杀者手上那件武器的冷却。
     *
     * <p>大地之鞭自己处决「那个」不返还：鞭子的冷却本来就该照常吃（死亡原因就是 {@code earth_whip}，
     * 手上也还握着鞭子）。拿别的武器（刀、左轮等）击杀才返，返的自然是那件武器。</p>
     */
    private static void onPlayerDeathWithKiller(Player victim, Player killer, ResourceLocation reason) {
        if (!(killer instanceof ServerPlayer attacker) || !(victim instanceof ServerPlayer target)) return;
        if (!isConverted(target)) return;
        if (PigBoAttack.WHIP_DEATH.equals(reason)) return;
        if (attacker.getMainHandItem().is(ModItems.EARTH_WHIP)) return;
        PigBoAttack.queueCooldownReturn(attacker);
    }

    private static PigBoConvertedPayload snapshot() {
        return new PigBoConvertedPayload(Set.copyOf(CONVERTED).stream().toList(),
                Set.copyOf(KOBE_SKINS).stream().toList(),
                Set.copyOf(PENALTY_CONVERTED).stream().toList());
    }

    private static void broadcast(MinecraftServer server) {
        if (server == null) return;
        PigBoConvertedPayload packet = snapshot();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private static void clear(MinecraftServer server) {
        CONVERTED.clear();
        KOBE_SKINS.clear();
        PENALTY_CONVERTED.clear();
        LAST_BLOCKED_NOTICE.clear();
        broadcast(server);
    }

    public static boolean isConverted(Player player) {
        return player != null && CONVERTED.contains(player.getUUID());
    }

    /** 非杀手阵营造成的转化不会取消原本适用的小脑惩罚。 */
    public static boolean keepsXiaonao(UUID playerId) {
        return PENALTY_CONVERTED.contains(playerId);
    }

    /** 米莉亚交换身份时，“那个”及其彩蛋皮肤随身份一起交换；换回再调用一次即可还原。 */
    public static void swapStatus(ServerPlayer a, ServerPlayer b) {
        UUID aId = a.getUUID();
        UUID bId = b.getUUID();
        if (aId.equals(bId)) return;
        boolean aConverted = CONVERTED.contains(aId);
        boolean bConverted = CONVERTED.contains(bId);
        boolean aKobe = KOBE_SKINS.contains(aId);
        boolean bKobe = KOBE_SKINS.contains(bId);
        boolean aPenalty = PENALTY_CONVERTED.contains(aId);
        boolean bPenalty = PENALTY_CONVERTED.contains(bId);
        if (aConverted == bConverted && aKobe == bKobe && aPenalty == bPenalty) return;
        setMembership(CONVERTED, aId, bConverted);
        setMembership(CONVERTED, bId, aConverted);
        setMembership(KOBE_SKINS, aId, bKobe);
        setMembership(KOBE_SKINS, bId, aKobe);
        setMembership(PENALTY_CONVERTED, aId, bPenalty);
        setMembership(PENALTY_CONVERTED, bId, aPenalty);
        broadcast(a.getServer());
    }

    private static void setMembership(Set<UUID> set, UUID player, boolean present) {
        if (present) set.add(player);
        else set.remove(player);
    }

    /** 波奇首次转化得金币；其他职业使用鞭子可转化，但不得金币。 */
    public static boolean convert(ServerPlayer attacker, ServerPlayer target, boolean awardCoin) {
        if (!CONVERTED.add(target.getUUID())) return false;
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(attacker.level());
        SRERole attackerRole = game == null ? null : game.getRole(attacker);
        if (attackerRole != null && !SREGameWorldComponent.isKillerTeamRoleStatic(attackerRole)) {
            PENALTY_CONVERTED.add(target.getUUID());
        }
        int oneIn = MozzarellaConfig.get().pigBoKobeSkinOneIn;
        if (oneIn > 0 && ThreadLocalRandom.current().nextInt(oneIn) == 0) {
            KOBE_SKINS.add(target.getUUID());
        }
        if (awardCoin) SREPlayerShopComponent.KEY.get(attacker).addToBalance(100);
        broadcast(attacker.getServer());
        if (!awardCoin) {
            attacker.displayClientMessage(Component.translatable("message.mozzarella.pig_bo.converted_no_coin")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return true;
    }

    public static boolean isCivilianOrSheriff(Player player) {
        if (!(player instanceof ServerPlayer)) return false;
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) return false;
        SRERole role = game.getRole(player);
        return role != null && role.isInnocent() && !role.isNeutrals();
    }

    /** 纯判定；调用方在实际取消攻击时发提示。 */
    public static boolean shouldBlock(ServerPlayer attacker, ServerPlayer victim) {
        if (!isCivilianOrSheriff(attacker) || isConverted(victim)) return false;
        return hasConvertedNearby(attacker);
    }

    /** 同一攻击者对同一目标两次提示之间的最短间隔（tick）。见 {@link #notifyBlockedKill}。 */
    private static final long BLOCKED_NOTICE_COOLDOWN = 20L;

    /**
     * 聊天栏单独一行；保留红美铃等职业已有的动作栏提示。
     *
     * <p>去重口径：同一攻击者对<b>同一目标</b>每 {@link #BLOCKED_NOTICE_COOLDOWN} tick 最多提示一次。
     * 原实现按"同一 gameTime 且同一目标"去重，实际只挡住"同一刻的重复调用"——而毒气云那类路径
     * 每 tick 都会重新判定，于是每秒刷 20 条聊天提示与 20 个 HUD 包。</p>
     */
    public static void notifyBlockedKill(ServerPlayer attacker, ServerPlayer target) {
        long gameTime = attacker.serverLevel().getGameTime();
        BlockedNotice previous = LAST_BLOCKED_NOTICE.get(attacker.getUUID());
        if (previous != null && previous.target().equals(target.getUUID())
                && gameTime - previous.gameTime() < BLOCKED_NOTICE_COOLDOWN) {
            return;
        }
        LAST_BLOCKED_NOTICE.put(attacker.getUUID(), new BlockedNotice(target.getUUID(), gameTime));
        Component message = Component.translatable("message.mozzarella.pig_bo.restricted")
                .withStyle(ChatFormatting.YELLOW);
        attacker.displayClientMessage(message, false);
        ServerPlayNetworking.send(attacker, PigBoBlockedKillPayload.INSTANCE);
    }

    /**
     * 攻击者附近是否有存活的被转化者（三维距离，不检查墙）。
     *
     * <p>遍历的是<b>被转化者集合</b>，不是全部玩家：本判定在毒气云那类路径上会被每个受毒玩家
     * 每 tick 调用一次，原来按 {@code serverLevel.players()} 全量遍历；本局没有转化时集合为空，
     * 直接 O(1) 返回。</p>
     */
    public static boolean hasConvertedNearby(ServerPlayer attacker) {
        if (CONVERTED.isEmpty()) {
            return false;
        }
        MinecraftServer server = attacker.getServer();
        if (server == null) {
            return false;
        }
        int range = Math.max(0, MozzarellaConfig.get().pigBoRestrictedKillRange);
        double limit = (double) range * range;
        for (UUID id : CONVERTED) {
            ServerPlayer other = server.getPlayerList().getPlayer(id);
            if (other != null && GameUtils.isPlayerAliveAndSurvival(other)
                    && other.distanceToSqr(attacker) <= limit) {
                return true;
            }
        }
        return false;
    }
}
