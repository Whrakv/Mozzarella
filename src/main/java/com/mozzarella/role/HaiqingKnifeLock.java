package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.HaiqingKnifeLockPayload;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 命运少女的刀模式指示（1.13 计划，取代旧"刀锁"）：场上"有击杀能力的杀手队友"存在（≥1）时，
 * 她的刀进入<b>创伤模式</b>——刀仍可用，但命中不击杀、改为施加【命运创伤】（见 {@link HaiqingTrauma}）；
 * 队友清零则恢复直接击杀。
 *
 * <p><b>队友数是每次现数的</b>，没有任何缓存：中立变狼、队友被【命运的指引】换走、
 * 队友死亡，下一次判定就是新数字。所以刀模式会在场面变化的那一刻自动切换。</p>
 *
 * <p>另外每 10 tick 把模式状态同步给她自己一份，客户端据此把手里的刀染色
 * （{@link com.mozzarella.network.HaiqingKnifeLockPayload}）——<b>蓝刀 = 创伤模式
 * （不击杀、静音）</b>，<b>红刀 = 击杀模式（正常出声）</b>，与角色说明文案一致。
 * 客户端不能自己数——别人的职业未必同步过去。</p>
 */
public final class HaiqingKnifeLock {

    /** 上一次发给该玩家的模式状态，用来只在变化时发包。 */
    private static final Map<UUID, Boolean> LAST_SENT = new HashMap<>();

    private HaiqingKnifeLock() {
    }

    /** 场上"除自己以外、拥有击杀能力（{@link SRERole#isKiller()}）且存活"的玩家数。 */
    public static int countKillCapableTeammates(Player self) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(self.level());
        int count = 0;
        for (Player other : self.level().players()) {
            if (other == self || other.getUUID().equals(self.getUUID())) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            SRERole role = game.getRole(other);
            if (role != null && role.isKiller()) {
                count++;
            }
        }
        return count;
    }

    /** 创伤模式：存在击杀能力队友（≥1）时，刀命中改为施加【命运创伤】。 */
    public static boolean isTraumaMode(Player self) {
        return countKillCapableTeammates(self) > 0;
    }

    // ==================== 同步给本人 ====================

    public static void serverTick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) {
                continue;
            }
            SRERole role = SREGameWorldComponent.KEY.get(level).getRole(player);
            boolean isHaiqing = role != null && role.identifier().equals(HaiqingRole.ID);
            // 1.13.2.24：全场扫描只在命运少女身上做，且只做一次——原来 isTraumaMode 数一遍、
            // 发包参数里再数一遍（同一个玩家每 10 tick 两次 O(n) 玩家扫描）。非命运少女不入此项，
            // 她们只在"状态真的翻转、要发包"那一刻才算一次（与改前的开销一致）。
            int killCapable = -1;
            // 不是命运少女就按"非创伤模式"发，免得换职业之后刀还红着
            boolean traumaMode = false;
            if (isHaiqing) {
                killCapable = countKillCapableTeammates(player);
                traumaMode = killCapable > 0;
            }
            Boolean previous = LAST_SENT.get(player.getUUID());
            if (previous != null && previous == traumaMode) {
                continue;
            }
            LAST_SENT.put(player.getUUID(), traumaMode);
            // Bug 修复 101：命运少女失去最后一名击杀能力队友（创伤模式 → 直接击杀），
            // 快捷栏标题 + 各自音效提示她本人与所有创伤者（见 HaiqingTrauma#notifyTeammatesGone）。
            if (isHaiqing && previous != null && previous && !traumaMode) {
                HaiqingTrauma.notifyTeammatesGone(player);
            }
            if (killCapable < 0) {
                killCapable = countKillCapableTeammates(player);
            }
            ServerPlayNetworking.send(player, new HaiqingKnifeLockPayload(traumaMode, killCapable));
        }
    }

    /** 开局清理跨局残留。 */
    public static void reset() {
        LAST_SENT.clear();
    }
}
