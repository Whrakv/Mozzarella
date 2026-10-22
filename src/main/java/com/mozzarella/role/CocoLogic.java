package com.mozzarella.role;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.CocoWitchStatePayload;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 泽渡可可的被动与【魔女化】状态机（见 {@link CocoRole}）。
 *
 * <p>两条被动都只做一件事：<b>加快 san 掉落</b>。宿主的 {@code MOOD_DRAIN_REDUCTION} 只能减速
 * （{@code getMoodDrainMultiplier} 恒 ≤1），没有加速档，所以这里按宿主自己的公式
 * {@code tasks.size() * MOOD_DRAIN} 手动补扣差额。</p>
 *
 * <p>两条被动的倍率是同一个值（投稿原文"多个 50%"与"1.5 倍"是一回事），只是触发条件相反：
 * 相处满 {@code cocoSocialSeconds} 秒触发【嘴臭】，独处满 {@code cocoAloneSeconds} 秒触发
 * 【捉迷藏创伤综合征】。于是她被迫在两个计时器之间来回横跳，哪边都待不久。</p>
 */
public final class CocoLogic {

    /** 每秒 tick 数。 */
    private static final int TPS = 20;

    /** 与人相处的判定半径（格）。 */
    private static final double SOCIAL_RADIUS = 8.0;

    /**
     * 魔女爪的死亡原因。可可是中立（{@code isInnocent=false}），杀好人不会走
     * {@code OnTeammateKilledTeammate}，所以这里不必蹭小脑白名单的 path，用自己的名字更清晰。
     */
    public static final ResourceLocation WITCH_CLAW_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(com.mozzarella.MozzarellaMod.MOD_ID, "witch_claw");

    /** 魔女化超时，可可自己倒下。 */
    public static final ResourceLocation WITCH_TIMEOUT_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(com.mozzarella.MozzarellaMod.MOD_ID, "witch_timeout");

    /** 魔女化中的可可 → 倒计时结束的 gametime。 */
    private static final Map<UUID, Long> witchDeadline = new HashMap<>();
    /** 已经魔女化过的人（用于胜负判定，死后也保留）。 */
    private static final Set<UUID> witched = new HashSet<>();
    /** 连续相处 / 连续独处的 tick 计数。 */
    private static final Map<UUID, Integer> socialTicks = new HashMap<>();
    private static final Map<UUID, Integer> aloneTicks = new HashMap<>();
    /** 碎盾时刻 → 恢复盾的 gametime。 */
    private static final Map<UUID, Long> shieldRegen = new HashMap<>();
    /** 魔女爪对每个目标的累计命中次数：可可 UUID → (目标 UUID → 次数)。 */
    private static final Map<UUID, Map<UUID, Integer>> clawHits = new HashMap<>();
    /** 被动收入计时。 */
    private static final Map<UUID, Integer> incomeTicks = new HashMap<>();

    private CocoLogic() {
    }

    // ==================== 查询 ====================

    public static boolean isWitch(ServerPlayer p) {
        return witched.contains(p.getUUID());
    }

    /** 场上是否还有除她之外的存活玩家（魔女化胜负判定用）。 */
    public static boolean hasOtherAlivePlayer(ServerPlayer coco) {
        for (ServerPlayer p : coco.serverLevel().players()) {
            if (!p.getUUID().equals(coco.getUUID()) && GameUtils.isPlayerAliveAndSurvival(p)) {
                return true;
            }
        }
        return false;
    }

    // ==================== 每 tick ====================

    public static void serverTick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
            if (!gw.isRunning()) {
                continue;
            }
            for (ServerPlayer p : level.players()) {
                if (!isCoco(gw, p) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                    continue;
                }
                tickIncome(p);
                if (witchDeadline.containsKey(p.getUUID())) {
                    tickWitch(p, level);
                } else {
                    tickPassives(p, level);
                }
            }
        }
    }

    /** 初始 100 金币是开局给的，之后每 {@code cocoIncomeSeconds} 秒 +{@code cocoIncomeAmount}。 */
    private static void tickIncome(ServerPlayer p) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int interval = Math.max(1, cfg.cocoIncomeSeconds) * TPS;
        int t = incomeTicks.merge(p.getUUID(), 1, Integer::sum);
        if (t >= interval) {
            incomeTicks.put(p.getUUID(), 0);
            SREPlayerShopComponent.KEY.get(p).addToBalance(cfg.cocoIncomeAmount);
        }
    }

    // ==================== 被动：嘴臭 / 捉迷藏创伤综合征 ====================

    private static void tickPassives(ServerPlayer coco, ServerLevel level) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        UUID id = coco.getUUID();
        boolean nearSomeone = hasCompanyNearby(coco, level);

        if (nearSomeone) {
            aloneTicks.put(id, 0);
            socialTicks.merge(id, 1, Integer::sum);
        } else {
            socialTicks.put(id, 0);
            aloneTicks.merge(id, 1, Integer::sum);
        }

        boolean badMouth = socialTicks.getOrDefault(id, 0) >= Math.max(0, cfg.cocoSocialSeconds) * TPS;
        boolean trauma = aloneTicks.getOrDefault(id, 0) >= Math.max(0, cfg.cocoAloneSeconds) * TPS;
        if (badMouth || trauma) {
            drainExtraMood(coco, cfg.cocoMoodDrainExtraPercent / 100.0F);
        }

        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(coco);
        if (mood.getMood() <= 0F) {
            becomeWitch(coco, level);
        }
    }

    /** 半径内是否有其他存活玩家。 */
    private static boolean hasCompanyNearby(ServerPlayer coco, ServerLevel level) {
        double r2 = SOCIAL_RADIUS * SOCIAL_RADIUS;
        for (ServerPlayer p : level.players()) {
            if (p.getUUID().equals(coco.getUUID()) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (p.distanceToSqr(coco) <= r2) {
                return true;
            }
        }
        return false;
    }

    /**
     * 按宿主自己的掉落公式补扣差额。宿主每 tick 扣 {@code tasks.size() * MOOD_DRAIN}，
     * 这里再扣 {@code extra} 倍，合起来就是"加快 extra"。
     */
    private static void drainExtraMood(ServerPlayer coco, float extra) {
        int taskCount = SREPlayerTaskComponent.KEY.get(coco).tasks.size();
        if (taskCount <= 0) {
            return;
        }
        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(coco);
        float next = Math.max(0F, mood.getMood() - taskCount * GameConstants.MOOD_DRAIN * extra);
        mood.setMood(next);
    }

    // ==================== 魔女化 ====================

    private static void becomeWitch(ServerPlayer coco, ServerLevel level) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        UUID id = coco.getUUID();
        witched.add(id);
        witchDeadline.put(id, level.getGameTime() + (long) Math.max(1, cfg.cocoWitchSeconds) * TPS);
        socialTicks.remove(id);
        aloneTicks.remove(id);
        grantShield(coco);
        // 存档：她要是在魔女化期间倒下，全场就拨回这一刻（见 CocoRewind）。
        CocoRewind.snapshot(coco, level);
        // 魔女化期间全场所有人都计入千里眼，判定在客户端做，这里同步状态过去。
        ServerPlayNetworking.send(coco, new CocoWitchStatePayload(true));
        broadcast(level, Component.translatable("message.mozzarella.coco.witch_begin"));
    }

    private static void tickWitch(ServerPlayer coco, ServerLevel level) {
        UUID id = coco.getUUID();
        long deadline = witchDeadline.get(id);
        long now = level.getGameTime();

        // 盾碎后 cocoShieldRegenSeconds 秒未死则补回一格。
        Long regenAt = shieldRegen.get(id);
        if (regenAt != null && now >= regenAt) {
            shieldRegen.remove(id);
            grantShield(coco);
            // getArmor() 是"常驻 + 限时"之和（4.3.6 起限时护盾独立成池）；
            // 只看 armor 字段的话，顶着临时盾的时候也会开始倒计时补盾。
        } else if (regenAt == null && SREArmorPlayerComponent.KEY.get(coco).getArmor() <= 0) {
            shieldRegen.put(id,
                    now + (long) Math.max(0, MozzarellaConfig.get().cocoShieldRegenSeconds) * TPS);
        }

        long left = deadline - now;
        if (left <= 0) {
            // 超时未杀光：可可失败身亡。胜负由 CocoRole 判定，此处只负责让她退场。
            witchDeadline.remove(id);
            ServerPlayNetworking.send(coco, new CocoWitchStatePayload(false));
            broadcast(level, Component.translatable("message.mozzarella.coco.witch_timeout"));
            GameUtils.killPlayer(coco, true, null, WITCH_TIMEOUT_DEATH_REASON);
            return;
        }
        // 全场倒计时（屏幕上方 actionbar，存活玩家看不到聊天栏）。
        if (left % TPS == 0) {
            Component tip = Component.translatable("message.mozzarella.coco.witch_countdown", left / TPS);
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(tip, true);
            }
        }
    }

    /** 补一层<b>常驻</b>护盾（不动限时那一池；{@code setArmor} 自带 sync 与下限钳制）。 */
    private static void grantShield(ServerPlayer coco) {
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(coco);
        armor.setArmor(Math.max(armor.getNormalArmor(), 1));
    }

    /**
     * 魔女爪命中一次。同一目标累计到 {@code cocoClawHitsToKill} 下即致死，未达标只击退。
     *
     * @return true 表示本次命中已致死
     */
    public static boolean onClawHit(ServerPlayer coco, ServerPlayer target) {
        if (!witchDeadline.containsKey(coco.getUUID())) {
            return false;
        }
        Map<UUID, Integer> hits = clawHits.computeIfAbsent(coco.getUUID(), k -> new HashMap<>());
        int n = hits.merge(target.getUUID(), 1, Integer::sum);
        if (n >= Math.max(1, MozzarellaConfig.get().cocoClawHitsToKill)) {
            hits.remove(target.getUUID());
            GameUtils.killPlayer(target, true, coco, WITCH_CLAW_DEATH_REASON);
            return true;
        }
        return false;
    }

    /** 魔女化中的可可（供击退/攻击逻辑判定）。 */
    public static boolean isWitchActive(ServerPlayer p) {
        return witchDeadline.containsKey(p.getUUID());
    }

    /**
     * 【时间回溯】发生后的收尾：魔女化到此为止，可可自己保持死亡（她不在快照里）。
     *
     * <p>{@code witched} 故意不清——她确实魔女化过，胜负仍按"魔女化后必须杀光全场"算，
     * 而她已经死了，那条路自然就走不通了。</p>
     */
    static void onRewind(ServerPlayer coco) {
        UUID id = coco.getUUID();
        witchDeadline.remove(id);
        shieldRegen.remove(id);
        clawHits.remove(id);
        ServerPlayNetworking.send(coco, new CocoWitchStatePayload(false));
    }

    // ==================== 工具 ====================

    private static boolean isCoco(SREGameWorldComponent gw, ServerPlayer p) {
        var role = gw.getRole(p);
        return role != null && role.identifier().equals(CocoRole.ID);
    }

    private static void broadcast(ServerLevel level, Component text) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(text, true);
        }
    }

    /** 开局重置所有跨局状态。 */
    public static void onGameStart(ServerLevel level) {
        witchDeadline.clear();
        witched.clear();
        socialTicks.clear();
        aloneTicks.clear();
        shieldRegen.clear();
        clawHits.clear();
        incomeTicks.clear();
        CocoRewind.reset();
    }

    /**
     * 发放初始金币。挂 {@code ModdedRoleAssigned} 而非 {@code OnGameStarted}——
     * <b>轮抽模式下后者来得太早</b>：它虽然排在 {@code initializeGame} 之后，但轮抽的
     * {@code initializeGame} 只负责建池、启动轮抽流程，真正的角色分配要等玩家轮流选完，
     * 是很多 tick 之后的事。那一刻场上没有任何人有角色，按角色筛人一个也筛不到，钱发不出去。
     *
     * <p>{@code ModdedRoleAssigned} 在角色真正落到玩家头上时触发，所有模式都会走——宿主自己
     * 给杀手发初始金币也在同一处。</p>
     */
    public static void onRoleAssigned(ServerPlayer player, SRERole role) {
        if (role == null || !role.identifier().equals(CocoRole.ID)) {
            return;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        int start = MozzarellaConfig.get().cocoStartCoins;
        if (shop.balance < start) {
            shop.setBalance(start);
        }
    }
}
