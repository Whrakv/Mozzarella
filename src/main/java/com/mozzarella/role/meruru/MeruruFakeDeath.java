package com.mozzarella.role.meruru;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.InstinctImmunityPayload;
import com.mozzarella.role.HikamiMeruruRole;

import io.wifi.starrailexpress.SRE;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 【被动·魔女体质】：被击杀时不会真正死去，而是留下一具<b>假尸体</b>，一段时间后复活；
 * 假死期间再挨一下才真死。每局次数可配（默认 1）。
 *
 * <h3>口径（2.8.12 起与亡语杀手同骨架、不同手感）</h3>
 * <p>亡语杀手那套是"人还活着、只是被渲染成一具假尸体，打击点就在那具尸体上"，不是真死。
 * 这里同样<b>拦下死亡</b>，然后：</p>
 * <ol>
 *   <li>在她脚下生成一具 <b>假尸体实体</b>（{@code PlayerBodyEntity} +
 *       {@code isFakeBody/vultured} + 死因 {@code mozzarella:hikami_meruru_alive}），
 *       别人看到的就是这具尸体；宿主与验尸职业本来就按这些标志跳过它
 *       （"她还活着 / 啃不了 / 拿不到物品"因此天然成立）；</li>
 *   <li>把她本人藏起来（隐身），<b>只保留"缓慢爬行"</b>：{@code USED_BANED}（不能使用物品）
 *       + {@code VOICE_SILENCE}（不能说话），移动速度用缓慢效果压到
 *       {@code meruruFakeCrawlSpeedPercent}%（默认 10%，比亡语杀手的缓慢 IV／40% 更慢）。
 *       假尸体<b>跟着她走</b>，所以别人看到的是"一具在地上慢慢挪的尸体"；</li>
 *   <li><b>打那具假尸体 / 打她本人 = 真死</b>（两个入口都接了）；</li>
 *   <li>{@code meruruFakeParticleSeconds} 秒后开始冒绿色粒子，
 *       {@code meruruReviveSeconds} 秒后清假尸、恢复本体，<b>就地</b>复活（爬到哪里就在哪里起来）。</li>
 * </ol>
 *
 * <p><b>没有</b>亡语杀手那两条能力：不能拖着尸体走，也不能靠碰到别的尸体提前复活。</p>
 *
 * <h3>钩子位置（2.8.12 修正）</h3>
 * <p>宿主 {@code GameMode} 里的死亡闸门顺序是：{@code AllowPlayerDeath} → {@code AllowPlayerDeathWithKiller}
 * →（护甲/护盾结算）→ {@code AfterShieldAllowPlayerDeath} → {@code AfterShieldAllowPlayerDeathWithKiller}。
 * 2.8.11 之前挂在前两个（<b>护盾之前</b>），带盾时会把护盾白留着、先转假死；现在只挂最后一个
 * ——护盾先被正常消耗，真正会死的伤害才转假死；该事件的 killer 参数在无凶手时是 {@code null}。</p>
 *
 * <h3>击杀者补偿</h3>
 * <p>因为死亡被我们拦下了，宿主不会自己发击杀奖励，所以转化成假死时<b>由我们补</b>：
 * 金币 {@code meruruFakeDeathKillReward}（默认 100）与对局时间
 * {@code meruruFakeDeathKillTimeBonusSeconds}（默认 30 秒），与正常击杀的体感对齐。
 * 之后打假尸体致死<b>不再</b>给第二次奖励。</p>
 *
 * <h3>掉线 / 回放</h3>
 * <p>2.8.12 起掉线会立刻清掉假尸体与全部锁定（{@code ServerPlayConnectionEvents.DISCONNECT}，
 * 另有一层 tick 兜底），不会在世界里留一具孤儿尸体；复活时写一条
 * {@code GameReplayManager#recordPlayerRevival}，回放里能看到她站起来。</p>
 */
public final class MeruruFakeDeath {

    /** 假尸体的死因标记：验尸职业读到它就会显示"她还活着"。 */
    public static final ResourceLocation ALIVE_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hikami_meruru_alive");

    /** 直觉免疫的续期间隔（刻）。不再每 tick 广播：2 秒一次足够，掉线重连也能追上。 */
    private static final int IMMUNITY_REFRESH_TICKS = 40;

    /** 注册时记下的职业对象，回放要用（{@code recordPlayerRevival(uuid, role)}）。 */
    private static SRERole role;

    /** 一条正在进行的假死。 */
    private static final class FakeDead {
        final ServerLevel level;
        final UUID corpseId;
        final long particleAt;
        final long reviveAt;
        /** 假尸体实体（服务端对象；被清掉后为 null 或 isRemoved）。 */
        PlayerBodyEntity corpse;

        FakeDead(ServerLevel level, UUID corpseId, PlayerBodyEntity corpse, long particleAt, long reviveAt) {
            this.level = level;
            this.corpseId = corpseId;
            this.corpse = corpse;
            this.particleAt = particleAt;
            this.reviveAt = reviveAt;
        }
    }

    private static final Map<UUID, FakeDead> FAKE = new HashMap<>();
    private static final Map<UUID, Integer> USED = new HashMap<>();

    private MeruruFakeDeath() {
    }

    public static void register(SRERole meruruRole) {
        role = meruruRole;

        // ① 致死伤害：拦下死亡，转入假死（该事件在护盾结算之后触发；无凶手时 killer 为 null）
        io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller.EVENT.register(
                (victim, killer, reason) -> !enterFakeDeath(victim, killer));

        // ② 假死期间挨打 = 真死（打她本人）
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp && FAKE.containsKey(sp.getUUID()) && amount > 0.0F) {
                killForReal(sp, source.getEntity() instanceof ServerPlayer killer ? killer : null);
                return false;
            }
            return true;
        });

        // ③ 打那具假尸体同样算真死
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || !(entity instanceof PlayerBodyEntity body)) {
                return net.minecraft.world.InteractionResult.PASS;
            }
            UUID owner = body.getPlayerUuid();
            if (owner == null || !FAKE.containsKey(owner)) {
                return net.minecraft.world.InteractionResult.PASS;
            }
            if (world.getServer() != null) {
                ServerPlayer victim = world.getServer().getPlayerList().getPlayer(owner);
                if (victim != null) {
                    killForReal(victim, player instanceof ServerPlayer attacker ? attacker : null);
                }
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        });

        ServerTickEvents.END_SERVER_TICK.register(MeruruFakeDeath::tick);

        // ④ 掉线：立刻清假尸体与锁定（tick 里另有一层兜底，见 tickOffline）
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            FakeDead state = FAKE.remove(player.getUUID());
            if (state == null) {
                return;
            }
            discardCorpse(state);
            clearLocks(player);
            player.setInvisible(false);
            broadcastImmunity(server, player.getUUID(), 0);
        });

        // ⑤ 结算：她假死期间杀手的"消灭所有平民"不成立
        io.wifi.starrailexpress.event.AllowGameEnd.EVENT_END.register((level, status, forced) ->
                status == GameUtils.WinStatus.KILLERS && !FAKE.isEmpty()
                        ? GameUtils.WinStatus.NONE
                        : GameUtils.WinStatus.NOT_MODIFY);

        // ⑥ 假死期间不能说话（语音靠 VOICE_SILENCE 效果）
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
                !FAKE.containsKey(sender.getUUID()));

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset());
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> reset());
    }

    // ==================== 进入假死 ====================

    /** 返回 true 表示"已转入假死，请拦下这次死亡"。 */
    private static boolean enterFakeDeath(net.minecraft.world.entity.player.Player victimPlayer,
            net.minecraft.world.entity.player.Player killerPlayer) {
        if (!(victimPlayer instanceof ServerPlayer victim)) {
            return false;
        }
        ServerPlayer killer = killerPlayer instanceof ServerPlayer sp ? sp : null;
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!HikamiMeruruRole.isMeruru(victim) || FAKE.containsKey(victim.getUUID())) {
            return false;
        }
        int used = USED.getOrDefault(victim.getUUID(), 0);
        if (used >= Math.max(1, cfg.meruruWitchBodyUses)) {
            return false; // 次数用完：这次就真死
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return false;
        }
        USED.put(victim.getUUID(), used + 1);

        Vec3 at = victim.position();
        PlayerBodyEntity corpse = new PlayerBodyEntity(TMMEntities.PLAYER_BODY, level);
        corpse.setPlayerUuid(victim.getUUID());
        corpse.moveTo(at.x, at.y, at.z, victim.getYRot(), 0.0F);
        corpse.setYHeadRot(victim.getYHeadRot());
        level.addFreshEntity(corpse);
        PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(corpse);
        if (comp != null) {
            comp.isFakeBody = true;
            comp.vultured = true;
            comp.setNonInteractable(true);
            comp.setDeathReason(ALIVE_DEATH_REASON.toString());
        }

        long now = level.getGameTime();
        long reviveAt = now + Math.max(1, cfg.meruruReviveSeconds) * 20L;
        FAKE.put(victim.getUUID(), new FakeDead(level, corpse.getUUID(), corpse,
                now + Math.max(0, cfg.meruruFakeParticleSeconds) * 20L, reviveAt));

        // 她本人：藏起来 + 只锁"不能用物品 / 不能说话"，移动交给缓慢效果
        victim.setInvisible(true);
        lockDown(victim);
        // 直觉免疫：一次发足，之后每 2 秒续一次（2.8.12 之前是每 tick 广播一次全场）
        broadcastImmunity(victim.getServer(), victim.getUUID(),
                (int) Math.max(1L, reviveAt - level.getGameTime()));
        victim.displayClientMessage(Component
                .translatable("message.mozzarella.meruru.fake_death", cfg.meruruReviveSeconds)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);

        // 击杀者补偿：死亡被拦下了，宿主不会自己发
        if (killer != null) {
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(killer);
            if (shop != null && cfg.meruruFakeDeathKillReward > 0) {
                shop.addToBalance(cfg.meruruFakeDeathKillReward);
            }
            if (cfg.meruruFakeDeathKillTimeBonusSeconds > 0) {
                SREGameTimeComponent clock = SREGameTimeComponent.KEY.get(level);
                if (clock != null && clock.getTime() > 0) {
                    clock.setTime(clock.getTime() + cfg.meruruFakeDeathKillTimeBonusSeconds * 20);
                    clock.sync();
                }
            }
        }
        return true;
    }

    // ==================== 每 tick ====================

    private static void tick(MinecraftServer server) {
        if (FAKE.isEmpty()) {
            return;
        }
        for (UUID id : new java.util.ArrayList<>(FAKE.keySet())) {
            FakeDead state = FAKE.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                // 掉线（DISCONNECT 已被别的东西吞掉、或服务器正在关）：别把假尸体留在世界里
                tickOffline(server, id, state);
                continue;
            }
            lockDown(player);
            followCorpse(player, state);
            long now = player.level().getGameTime();
            if (now % IMMUNITY_REFRESH_TICKS == 0) {
                broadcastImmunity(server, id, (int) Math.max(0L, state.reviveAt - now));
            }
            if (now >= state.particleAt && player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        player.getX(), player.getY() + 0.3, player.getZ(), 4, 0.35, 0.2, 0.35, 0.0);
            }
            if (now >= state.reviveAt) {
                revive(player, state);
            }
        }
    }

    /** 掉线兜底：清假尸体、广播撤销免疫、丢状态（玩家对象已经拿不到了）。 */
    private static void tickOffline(MinecraftServer server, UUID id, FakeDead state) {
        FAKE.remove(id);
        discardCorpse(state);
        broadcastImmunity(server, id, 0);
    }

    /** 假尸体跟着她走：别人看到的是"一具在地上慢慢挪的尸体"。 */
    private static void followCorpse(ServerPlayer player, FakeDead state) {
        PlayerBodyEntity corpse = state.corpse;
        if (corpse == null || corpse.isRemoved()) {
            return;
        }
        corpse.setPos(player.getX(), player.getY(), player.getZ());
        corpse.setYRot(player.getYRot());
        corpse.setXRot(player.getXRot());
    }

    /**
     * 每 tick 续期的锁定：<b>不再</b>禁移（2.8.12 起允许极慢爬行），只锁物品与语音。
     *
     * <p>速度用原版缓慢效果压到配置的百分比：缓慢 I = 85%、IV = 40%、VI = 10%，
     * 所以 40% 正好等于亡语杀手的档位，默认 10% 比它更慢。</p>
     */
    private static void lockDown(ServerPlayer player) {
        int crawlPercent = MozzarellaConfig.get().meruruFakeCrawlSpeedPercent;
        if (crawlPercent < 100) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40,
                    slownessAmplifier(crawlPercent), false, false, false));
        }
        player.addEffect(new MobEffectInstance(ModEffects.USED_BANED, 40, 0, false, false, false));
        player.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, 40, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, false));
        player.setInvisible(true);
    }

    /**
     * 目标速度百分比 → 原版缓慢的 amplifier（每级 −15%，从 I 的 85% 起）。
     *
     * <p>10% → amp 5（VI）、25% → amp 4（V）、40% → amp 3（IV，与亡语杀手同档）；
     * 85% 以上无法再细调，直接返回 0。</p>
     */
    private static int slownessAmplifier(int percent) {
        int p = Math.max(1, Math.min(100, percent));
        if (p >= 85) {
            return 0;
        }
        int amp = (int) Math.round((1.0 - p / 100.0) / 0.15) - 1;
        return Math.max(0, Math.min(6, amp));
    }

    private static void clearLocks(ServerPlayer player) {
        player.removeEffect(ModEffects.MOVE_BANED);
        player.removeEffect(ModEffects.TURN_BANED);
        player.removeEffect(ModEffects.USED_BANED);
        player.removeEffect(ModEffects.VOICE_SILENCE);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.INVISIBILITY);
    }

    // ==================== 复活 / 真死 ====================

    /** 就地复活（爬到哪里就在哪里起来），并写一条回放复活记录。 */
    private static void revive(ServerPlayer player, FakeDead state) {
        FAKE.remove(player.getUUID());
        discardCorpse(state);
        clearLocks(player);
        player.setInvisible(false);
        player.setHealth(player.getMaxHealth());
        broadcastImmunity(player.getServer(), player.getUUID(), 0);
        player.displayClientMessage(Component
                .translatable("message.mozzarella.meruru.revived")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        recordRevival(player);
    }

    /** 回放：{@code GameReplayManager#recordPlayerRevival}（宿主亡语杀手的 revive 里同样有这一句）。 */
    private static void recordRevival(ServerPlayer player) {
        if (role == null || SRE.REPLAY_MANAGER == null) {
            return;
        }
        try {
            SRE.REPLAY_MANAGER.recordPlayerRevival(player.getUUID(), role);
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("Meruru revive replay record failed", t);
        }
    }

    /** 假死期间挨打：清掉假尸体与所有锁定，然后走宿主的真实死亡流程（不再给击杀奖励）。 */
    public static void killForReal(ServerPlayer victim, ServerPlayer killer) {
        FakeDead state = FAKE.remove(victim.getUUID());
        if (state == null) {
            return;
        }
        discardCorpse(state);
        clearLocks(victim);
        victim.setInvisible(false);
        if (victim.getServer() != null) {
            broadcastImmunity(victim.getServer(), victim.getUUID(), 0);
        }
        GameUtils.killPlayer(victim, true, killer, ALIVE_DEATH_REASON);
    }

    private static void discardCorpse(FakeDead state) {
        PlayerBodyEntity corpse = state.corpse;
        if (corpse != null && !corpse.isRemoved()) {
            corpse.discard();
            return;
        }
        // 兜底：按 uuid 在附近找（老状态 / 引用丢了的情况）
        if (state.level == null) {
            return;
        }
        for (Entity entity : state.level.getEntities(TMMEntities.PLAYER_BODY,
                new net.minecraft.world.phys.AABB(-30000, -30000, -30000, 30000, 30000, 30000), e -> true)) {
            if (entity instanceof PlayerBodyEntity body && state.corpseId.equals(body.getUUID())) {
                body.discard();
                return;
            }
        }
    }

    // ==================== 直觉免疫广播 ====================

    /**
     * 广播"这位玩家在直觉里看不见 / 恢复可见"（复用汉娜飘浮那条链路）。
     *
     * <p>直觉高亮算在观察者自己的客户端上，服务端改不了别人的画面；{@code remainingTicks = 0}
     * 表示撤销。2.8.12 之前这里每 tick 向全场发一次（20 次/秒），现在改为进入时发足、
     * 之后每 2 秒续一次。</p>
     */
    private static void broadcastImmunity(MinecraftServer server, UUID id, int remainingTicks) {
        if (server == null) {
            return;
        }
        InstinctImmunityPayload payload = new InstinctImmunityPayload(id, remainingTicks);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    // ==================== 工具 ====================

    public static boolean isFakeDead(UUID id) {
        return FAKE.containsKey(id);
    }

    /**
     * 强制清掉假死（不复活、也不击杀）——给阶段③「魔女杀手」用。
     *
     * <p>强制击杀会跳过我们的 {@code AfterShieldAllowPlayerDeathWithKiller} 钩子，如果不清状态，
     * 计时复活会在她已经死掉之后把她"救回来"。这里只负责收尾：销毁假尸体、解锁、撤销直觉免疫。</p>
     */
    public static void clearForced(UUID id) {
        FakeDead state = FAKE.remove(id);
        if (state == null) {
            return;
        }
        discardCorpse(state);
        MinecraftServer server = state.level == null ? null : state.level.getServer();
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(id);
        if (player != null) {
            clearLocks(player);
            player.setInvisible(false);
        }
        broadcastImmunity(server, id, 0);
    }

    public static void reset() {
        for (FakeDead state : FAKE.values()) {
            discardCorpse(state);
        }
        FAKE.clear();
        USED.clear();
    }
}
