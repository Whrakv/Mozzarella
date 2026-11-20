package com.mozzarella.role.ema;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.EmaPanelPayload;
import com.mozzarella.network.EmaStatePayload;
import com.mozzarella.role.NikaidoHiroRole;
import com.mozzarella.role.SakurabaEmaRole;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 樱羽艾玛的全部服务端逻辑：三阶段状态机、【挚友继承】、阶段③面板与强制击杀。
 *
 * <h3>阶段</h3>
 * <ul>
 *   <li><b>未觉醒</b>（开局 {@code emaRevealSeconds} 秒内）：客户端把她的职业显示成「平民」，
 *       技能不可用（{@link EmaStatePayload#active()} 为 false）。</li>
 *   <li><b>阶段①</b>：每隔 {@code emaStage1CooldownMin~Max} 秒，对半径内<b>不隔墙</b>的随机一名玩家
 *       扣除其体力上限的 {@code emaStage1DrainPercent}%；同时自身挂宿主的两档
 *       {@code STAMINA_RECOVERY}（1.75× / 2.5× / 3.25×）。</li>
 *   <li><b>阶段②</b>：完成 {@code emaQuestsToStage2} 个任务后解锁。按技能键对准星 18 格内的玩家
 *       施放缓慢 3（可对队友），自身回复 {@code emaStage2HealPercent}% 体力；命中 30 秒冷却、
 *       未命中 3 秒冷却。</li>
 *   <li><b>阶段③</b>：场上平民阵营（含警长）只剩 {@code emaStage3CivilianThreshold} 人时解锁，
 *       技能改名「魔女杀手」：按技能键打开面板，选 1 名玩家二次确认后<b>强制击杀</b>
 *       （无视护盾与一切免死，击杀前先清掉目标的假死状态）。一局一次。</li>
 * </ul>
 */
public final class EmaRuntime {

    /** 主动技能 id（lang 键 {@code skill.mozzarella.ema.drain}）。 */
    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ema_drain");

    /** 阶段③击杀的死因（结算显示用）。 */
    public static final ResourceLocation WITCH_KILL_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ema_witch_kill");

    /** 单条状态。 */
    private static final class State {
        int stage;
        boolean revealed;
        boolean stage3Used;
        int quests;
        long revealAt;
        long nextDrainAt;
        long lastSentStage = -1;
        boolean lastSentActive;
        boolean sent;

        boolean dirty() {
            return !sent || lastSentStage != stage || lastSentActive != revealed;
        }
    }

    /** 一条要重复发送的动作栏文本（原版 actionbar 只有约 2 秒，发两次凑到 3 秒）。 */
    private record Pending(UUID player, Component text, long resendAt) {
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static SRERole role;
    private static long gameStartTick = -1L;

    private EmaRuntime() {
    }

    public static void register(SRERole emaRole) {
        role = emaRole;

        RoleSkill.register(emaRole, RoleSkill.skill(
                SKILL_ID,
                "skill.mozzarella.ema.drain",
                EmaRuntime::onSkill)
                .showOnHud(true)
                .cooldownTicks(0)
                .build());

        ServerTickEvents.END_SERVER_TICK.register(EmaRuntime::tick);

        // 挚友继承：希罗的尸体一生成就能从尸体物品栏里拿钢笔
        io.wifi.starrailexpress.event.OnPlayerDeathWithBody.EVENT.register(EmaRuntime::onPlayerDeathWithBody);

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> {
            reset();
            gameStartTick = level.getGameTime();
        });
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> reset());
    }

    // ==================== 每 tick ====================

    private static void tick(MinecraftServer server) {
        flushPending(server);
        if (role == null) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        SREGameWorldComponent game = null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (game == null && player.level() instanceof ServerLevel level) {
                game = SREGameWorldComponent.KEY.get(level);
                break;
            }
        }
        if (game == null) {
            return;
        }
        long now = server.overworld() == null ? 0L : server.overworld().getGameTime();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SRERole current = game.getRole(player);
            if (!SakurabaEmaRole.isEma(current)) {
                STATES.remove(player.getUUID());
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                STATES.remove(player.getUUID());
                continue;
            }
            State st = STATES.computeIfAbsent(player.getUUID(), id -> {
                State s = new State();
                long start = gameStartTick < 0 ? now : gameStartTick;
                s.revealAt = start + Math.max(0, cfg.emaRevealSeconds) * 20L;
                return s;
            });

            // 觉醒
            if (!st.revealed && now >= st.revealAt) {
                st.revealed = true;
                st.stage = 1;
                st.nextDrainAt = now + rollDrainDelay(cfg);
                send(player, "message.mozzarella.ema.revealed");
            }

            if (st.revealed) {
                // 阶段②：完成任务数
                if (st.stage < 2 && cfg.emaQuestsToStage2 > 0 && st.quests >= cfg.emaQuestsToStage2) {
                    st.stage = 2;
                    sendTimed(player, Component.translatable("message.mozzarella.ema.stage2"), 60);
                }
                // 阶段③：平民阵营（含警长）只剩阈值
                if (st.stage < 3 && cfg.emaStage3CivilianThreshold > 0 && cfg.emaStage3Targets > 0) {
                    int aliveCivilians = countAliveCivilians(server, game);
                    if (aliveCivilians <= cfg.emaStage3CivilianThreshold) {
                        st.stage = 3;
                        sendTimed(player, Component.translatable("message.mozzarella.ema.stage3"), 60);
                    }
                }
                if (st.stage == 1) {
                    tickStage1(player, st, cfg, now);
                }
            }

            if (st.dirty()) {
                ServerPlayNetworking.send(player, new EmaStatePayload(st.revealed, Math.max(1, st.stage), st.stage3Used));
                st.sent = true;
                st.lastSentStage = st.stage;
                st.lastSentActive = st.revealed;
            }
        }
    }

    /** 阶段①：体力恢复倍率效果 + 定时抽干一名随机目标。 */
    private static void tickStage1(ServerPlayer player, State st, MozzarellaConfig cfg, long now) {
        int tier = Math.max(1, Math.min(3, cfg.emaStage1RecoveryTier));
        player.addEffect(new MobEffectInstance(ModEffects.STAMINA_RECOVERY, 60, tier - 1, false, false, false));

        if (now < st.nextDrainAt) {
            return;
        }
        st.nextDrainAt = now + rollDrainDelay(cfg);
        ServerPlayer target = pickDrainTarget(player, cfg);
        if (target == null) {
            return;
        }
        SRERole targetRole = SREGameWorldComponent.KEY.get(target.level()).getRole(target);
        int max = targetRole == null ? 0 : targetRole.getMaxSprintTime(target);
        if (max <= 0) {
            return;
        }
        float drain = max * Math.max(0, Math.min(100, cfg.emaStage1DrainPercent)) / 100.0F;
        if (drain <= 0) {
            return;
        }
        PlayerStaminaGetter getter = (PlayerStaminaGetter) target;
        getter.starrailexpress$setStamina(Math.max(0.0F, getter.starrailexpress$getStamina() - drain));
        sendTimed(target, Component.translatable("message.mozzarella.ema.drained"), 60);
        if (cfg.emaStage1SelfHint) {
            sendTimed(player, Component.translatable("message.mozzarella.ema.drain_self", target.getGameProfile().getName()), 60);
        }
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.WITCH,
                    target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        }
    }

    private static long rollDrainDelay(MozzarellaConfig cfg) {
        int min = Math.max(0, cfg.emaStage1CooldownMinSeconds);
        int max = Math.max(0, cfg.emaStage1CooldownMaxSeconds);
        if (min > max) { // 跨字段校验：填反了按默认 5/15
            min = 5;
            max = 15;
        }
        if (max == 0) {
            return 20L * 15;
        }
        int span = max - min;
        int pick = min + (span <= 0 ? 0 : java.util.concurrent.ThreadLocalRandom.current().nextInt(span + 1));
        return Math.max(1, pick) * 20L;
    }

    private static ServerPlayer pickDrainTarget(ServerPlayer ema, MozzarellaConfig cfg) {
        if (!(ema.level() instanceof ServerLevel level)) {
            return null;
        }
        int radius = Math.max(0, cfg.emaStage1Radius);
        if (radius <= 0) {
            return null;
        }
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer other : level.players()) {
            if (other == ema || !GameUtils.isPlayerAliveAndSurvival(other) || other.isSpectator()) {
                continue;
            }
            if (other.distanceTo(ema) > radius) {
                continue;
            }
            if (!ema.hasLineOfSight(other)) { // 不隔墙
                continue;
            }
            pool.add(other);
        }
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.size()));
    }

    private static int countAliveCivilians(MinecraftServer server, SREGameWorldComponent game) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            SRERole r = game.getRole(p);
            if (r != null && (r.isInnocent() || r.isVigilanteTeam())) {
                n++;
            }
        }
        return n;
    }

    // ==================== 主动技能 ====================

    private static boolean onSkill(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer player = ctx.player();
        if (player == null || ctx.phase() != RoleSkill.Phase.PRESS) {
            return false;
        }
        State st = STATES.get(player.getUUID());
        if (st == null || !st.revealed) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        return switch (st.stage) {
            case 1 -> {
                send(player, "message.mozzarella.ema.uncontrolled");
                yield false;
            }
            case 2 -> castStage2(player, cfg);
            default -> openPanel(player, st, cfg);
        };
    }

    /** 阶段②：准星 18 格内、不隔墙的一名玩家 → 缓慢 3 + 自身回体力。 */
    private static boolean castStage2(ServerPlayer player, MozzarellaConfig cfg) {
        ServerPlayer target = rayTarget(player, Math.max(1, cfg.emaStage2Range));
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (target == null) {
            if (ability != null) {
                ability.setSkillCooldown(SKILL_ID, 3 * 20);
            }
            send(player, "message.mozzarella.ema.miss");
            return true;
        }
        int level = Math.max(1, Math.min(6, cfg.emaStage2SlowLevel));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                Math.max(1, cfg.emaStage2SlowSeconds) * 20, level - 1, false, true, true));

        SRERole r = SREGameWorldComponent.KEY.get(player.level()).getRole(player);
        int max = r == null ? 0 : r.getMaxSprintTime(player);
        if (max > 0) {
            PlayerStaminaGetter getter = (PlayerStaminaGetter) player;
            float heal = max * Math.max(0, Math.min(100, cfg.emaStage2HealPercent)) / 100.0F;
            getter.starrailexpress$setStamina(Math.min(max, getter.starrailexpress$getStamina() + heal));
        }
        if (ability != null) {
            ability.setSkillCooldown(SKILL_ID, Math.max(0, cfg.emaStage2CooldownSeconds) * 20);
        }
        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WITCH,
                    player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
        }
        send(player, "message.mozzarella.ema.hit", target.getGameProfile().getName());
        return true;
    }

    /** 从眼睛沿视线步进，找第一个落在包围盒内且视线可达的玩家。 */
    private static ServerPlayer rayTarget(ServerPlayer from, int range) {
        if (!(from.level() instanceof ServerLevel level)) {
            return null;
        }
        Vec3 eye = from.getEyePosition();
        Vec3 dir = from.getViewVector(1.0F).normalize();
        for (double d = 0.5; d <= range; d += 0.25) {
            Vec3 point = eye.add(dir.scale(d));
            for (ServerPlayer p : level.players()) {
                if (p == from || !GameUtils.isPlayerAliveAndSurvival(p) || p.isSpectator()) {
                    continue;
                }
                if (p.getBoundingBox().inflate(0.35).contains(point) && from.hasLineOfSight(p)) {
                    return p;
                }
            }
        }
        return null;
    }

    /** 阶段③：把候选列表发到客户端开面板。 */
    private static boolean openPanel(ServerPlayer player, State st, MozzarellaConfig cfg) {
        if (st.stage3Used) {
            send(player, "message.mozzarella.ema.witch_used");
            return false;
        }
        List<UUID> candidates = stage3Candidates(player, cfg);
        if (candidates.isEmpty()) {
            send(player, "message.mozzarella.ema.no_target");
            return false;
        }
        ServerPlayNetworking.send(player, new EmaPanelPayload(candidates));
        return false;
    }

    private static List<UUID> stage3Candidates(ServerPlayer ema, MozzarellaConfig cfg) {
        List<UUID> out = new ArrayList<>();
        if (!(ema.level() instanceof ServerLevel level)) {
            return out;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        int max = Math.max(0, cfg.emaStage3Targets);
        if (max <= 0) {
            return out;
        }
        for (ServerPlayer p : level.players()) {
            if (p == ema || !GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            SRERole r = game.getRole(p);
            if (r != null && (r.isInnocent() || r.isVigilanteTeam())) {
                continue; // 不选平民与警长
            }
            out.add(p.getUUID());
        }
        return out;
    }

    /** 客户端面板确认后回调（服务端再校验一次）。 */
    public static void onPick(ServerPlayer ema, UUID targetId) {
        State st = STATES.get(ema.getUUID());
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (st == null || st.stage < 3 || st.stage3Used) {
            return;
        }
        if (!stage3Candidates(ema, cfg).contains(targetId)) {
            return;
        }
        ServerPlayer target = ema.getServer() == null ? null
                : ema.getServer().getPlayerList().getPlayer(targetId);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            return;
        }
        // 先清掉目标身上的"假死"：否则我们自己的计时复活会把她救回来
        clearFakeDeath(target);
        GameUtils.forceKillPlayer(target, true, ema, WITCH_KILL_REASON);
        st.stage3Used = true;
        st.sent = false;
        send(ema, "message.mozzarella.ema.witch_kill", target.getGameProfile().getName());
    }

    /** 阶段③击杀前的假死清理（冰上梅露露 + 亡语杀手）。 */
    private static void clearFakeDeath(ServerPlayer target) {
        try {
            com.mozzarella.role.meruru.MeruruFakeDeath.clearForced(target.getUUID());
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("Ema: clear Meruru fake death failed: {}", t.toString());
        }
        try {
            var data = io.wifi.starrailexpress.api.data.RoleData.getNullable(
                    org.agmas.noellesroles.role_data.killer.InsaneKillerRoleData.class, target);
            if (data != null) {
                data.deathState = -1;
                data.isActive = false;
            }
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("Ema: clear insane-killer near-death failed: {}", t.toString());
        }
    }

    // ==================== 挚友继承 ====================

    private static void onPlayerDeathWithBody(Player victim, Player killer, ResourceLocation reason,
            PlayerBodyEntity body) {
        if (body == null || !MozzarellaConfig.get().emaInheritPen) {
            return;
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        SRERole victimRole = game.getRole(victim);
        if (victimRole == null || !NikaidoHiroRole.ID.equals(victimRole.identifier())) {
            return;
        }
        ServerPlayer ema = null;
        for (ServerPlayer p : level.players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p) && SakurabaEmaRole.isEma(game.getRole(p))) {
                ema = p;
                break;
            }
        }
        if (ema == null) {
            return; // 没有活着的艾玛 → 不转移
        }
        PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(body);
        if (comp == null || comp.getCorpseInventory() == null) {
            return;
        }
        net.minecraft.world.Container container = comp.getCorpseInventory();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty() || !stack.is(ModItems.HIRO_PEN)) {
                continue;
            }
            container.setItem(i, ItemStack.EMPTY);
            if (ema.getInventory().add(stack.copy())) {
                send(ema, "message.mozzarella.ema.pen");
            } else {
                container.setItem(i, stack); // 背包满：留在希罗尸体里
                send(ema, "message.mozzarella.ema.pen_fail");
            }
            return;
        }
    }

    // ==================== 文本 / 工具 ====================

    private static void send(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    /** 发两次（+2 秒补一次），让动作栏提示约 3 秒。 */
    private static void sendTimed(ServerPlayer player, Component text, int ticks) {
        player.displayClientMessage(text, true);
        if (ticks > 20) {
            PENDING.add(new Pending(player.getUUID(), text, player.serverLevel().getGameTime() + 40));
        }
    }

    private static void flushPending(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        long now = server.overworld() == null ? 0L : server.overworld().getGameTime();
        PENDING.removeIf(p -> {
            if (p.resendAt > now) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(p.player());
            if (player != null) {
                player.displayClientMessage(p.text(), true);
            }
            return true;
        });
    }

    /** 任务完成的回调（由职业类的 {@code onFinishQuest} 转发）：阶段②的进度就靠它。 */
    public static void onQuestFinished(Player player) {
        State st = STATES.get(player.getUUID());
        if (st != null) {
            st.quests++;
        }
    }

    public static void reset() {
        STATES.clear();
        PENDING.clear();
        gameStartTick = -1L;
    }

    /** 调试/查询用：某玩家当前阶段（0 = 未觉醒）。 */
    public static int stageOf(UUID id) {
        State st = STATES.get(id);
        return st == null ? 0 : st.stage;
    }
}
