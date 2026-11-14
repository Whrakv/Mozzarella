package com.mozzarella.role.meruru;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.HikamiMeruruRole;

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
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 【被动·魔女体质】：被击杀时不会真正死去，而是留下一具<b>假尸体</b>，一段时间后原地复活；
 * 假死期间再挨一下才真死。每局次数可配（默认 1）。
 *
 * <h3>与亡语杀手同一套口径（用户 2.6.3 的玩家视角说明）</h3>
 * <p>亡语杀手的假死是"<b>人还活着</b>、只是被渲染成一具假尸体，打击点就在那具尸体上"，
 * 不是真死。所以这里<b>拦下死亡</b>（\`AllowPlayerDeathWithKiller\` 返回 false），然后：</p>
 * <ol>
 *   <li>在她脚下生成一具 <b>假尸体实体</b>（{@code PlayerBodyEntity} +
 *       {@code isFakeBody/vultured} + 死因 {@code mozzarella:hikami_meruru_alive}），
 *       别人看到的就是这具尸体；宿主与验尸职业本来就按这些标志跳过它
 *       （"她还活着 / 啃不了 / 拿不到物品"因此天然成立）；</li>
 *   <li>把她本人藏起来（{@code setInvisible}）并锁死：{@code MOVE_BANED} + {@code TURN_BANED}
 *       + {@code VOICE_SILENCE} + {@code USED_BANED} 每 tick 续期，所以<b>不能移动、不能说话</b>；</li>
 *   <li><b>打那具假尸体 / 打她本人 = 真死</b>（两个入口都接了）；</li>
 *   <li>{@code meruruFakeParticleSeconds} 秒后尸体位置冒绿色粒子，
 *       {@code meruruReviveSeconds} 秒后清假尸、恢复本体，原地复活。</li>
 * </ol>
 *
 * <p><b>没有</b>亡语杀手那两条能力：不能拖着尸体走，也不能靠碰到别的尸体提前复活。</p>
 *
 * <h3>击杀者补偿</h3>
 * <p>因为死亡被我们拦下了，宿主不会自己发击杀奖励，所以转化成假死时<b>由我们补</b>：
 * 金币 {@code meruruFakeDeathKillReward}（默认 100）与对局时间
 * {@code meruruFakeDeathKillTimeBonusSeconds}（默认 30 秒），与正常击杀的体感对齐。
 * 之后打假尸体致死<b>不再</b>给第二次奖励。</p>
 */
public final class MeruruFakeDeath {

    /** 假尸体的死因标记：验尸职业读到它就会显示"她还活着"。 */
    public static final ResourceLocation ALIVE_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hikami_meruru_alive");

    /** 一条正在进行的假死。 */
    private static final class FakeDead {
        final Vec3 at;
        final UUID corpseId;
        final long particleAt;
        final long reviveAt;

        FakeDead(Vec3 at, UUID corpseId, long particleAt, long reviveAt) {
            this.at = at;
            this.corpseId = corpseId;
            this.particleAt = particleAt;
            this.reviveAt = reviveAt;
        }
    }

    private static final Map<UUID, FakeDead> FAKE = new HashMap<>();
    private static final Map<UUID, Integer> USED = new HashMap<>();

    private MeruruFakeDeath() {
    }

    public static void register() {
        // ① 致死伤害：拦下死亡，转入假死（有杀手 → 顺手补击杀奖励）
        io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller.EVENT.register(
                (victim, killer, reason) -> !enterFakeDeath(victim, killer));
        // 无杀手来源的死亡（陷阱/环境等）：同样转入假死，但没有击杀者可以补偿
        io.wifi.starrailexpress.event.AllowPlayerDeath.EVENT.register(
                (victim, reason) -> !enterFakeDeath(victim, null));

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

        // ④ 结算：她假死期间杀手的"消灭所有平民"不成立
        io.wifi.starrailexpress.event.AllowGameEnd.EVENT_END.register((level, status, forced) ->
                status == GameUtils.WinStatus.KILLERS && !FAKE.isEmpty()
                        ? GameUtils.WinStatus.NONE
                        : GameUtils.WinStatus.NOT_MODIFY);

        // ⑤ 假死期间不能说话（语音靠 VOICE_SILENCE 效果）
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
        FAKE.put(victim.getUUID(), new FakeDead(at, corpse.getUUID(),
                now + Math.max(0, cfg.meruruFakeParticleSeconds) * 20L,
                now + Math.max(1, cfg.meruruReviveSeconds) * 20L));

        // 她本人：藏起来 + 锁死
        victim.setInvisible(true);
        lockDown(victim);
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
                FAKE.remove(id); // 掉线：保持假死前的状态不做处理，等重连后发现已清
                continue;
            }
            // 2.8.11：假死期间对全场广播「直觉免疫」，否则杀手仍能透视到她的轮廓。
            broadcastInstinctImmunity(player);
            lockDown(player);
            if (player.distanceToSqr(state.at) > 0.25) {
                player.teleportTo(state.at.x, state.at.y, state.at.z);
            }
            long now = player.level().getGameTime();
            if (now >= state.particleAt && player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        state.at.x, state.at.y + 0.3, state.at.z, 4, 0.35, 0.2, 0.35, 0.0);
            }
            if (now >= state.reviveAt) {
                revive(player, state);
            }
        }
    }

    /** 把「她暂时不可被直觉看到」广播给全场（复用汉娜飘浮那套 InstinctImmunityPayload）。 */
    private static void broadcastInstinctImmunity(ServerPlayer player) {
        var server = player.getServer();
        if (server == null) {
            return;
        }
        var payload = new com.mozzarella.network.InstinctImmunityPayload(player.getUUID(), 60);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, payload);
        }
    }

    private static void lockDown(ServerPlayer player) {
        if (MozzarellaConfig.get().meruruFakeFreeze) {
            player.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, 40, 0, false, false, false));
            player.addEffect(new MobEffectInstance(ModEffects.TURN_BANED, 40, 0, false, false, false));
        }
        player.addEffect(new MobEffectInstance(ModEffects.USED_BANED, 40, 0, false, false, false));
        player.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, 40, 0, false, false, false));
        // 2.8.9（bug1）：持续隐身——只靠 setInvisible 会被同步/渲染覆盖，加效果更稳
        player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 40, 0, false, false, false));
        player.setInvisible(true);
    }

    private static void clearLocks(ServerPlayer player) {
        player.removeEffect(ModEffects.MOVE_BANED);
        player.removeEffect(ModEffects.TURN_BANED);
        player.removeEffect(ModEffects.USED_BANED);
        player.removeEffect(ModEffects.VOICE_SILENCE);
    }

    // ==================== 复活 / 真死 ====================

    private static void revive(ServerPlayer player, FakeDead state) {
        FAKE.remove(player.getUUID());
        discardCorpse(player, state);
        clearLocks(player);
        player.setInvisible(false);
        player.teleportTo(state.at.x, state.at.y, state.at.z);
        player.setHealth(player.getMaxHealth());
        player.displayClientMessage(Component
                .translatable("message.mozzarella.meruru.revived")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** 假死期间挨打：清掉假尸体与所有锁定，然后走宿主的真实死亡流程（不再给击杀奖励）。 */
    public static void killForReal(ServerPlayer victim, ServerPlayer killer) {
        FakeDead state = FAKE.remove(victim.getUUID());
        if (state == null) {
            return;
        }
        discardCorpse(victim, state);
        clearLocks(victim);
        victim.setInvisible(false);
        GameUtils.killPlayer(victim, true, killer, ALIVE_DEATH_REASON);
    }

    private static void discardCorpse(ServerPlayer player, FakeDead state) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        for (Entity entity : level.getEntities(TMMEntities.PLAYER_BODY,
                player.getBoundingBox().inflate(6.0), e -> true)) {
            if (entity instanceof PlayerBodyEntity body && state.corpseId.equals(body.getUUID())) {
                body.discard();
                return;
            }
        }
    }

    // ==================== 工具 ====================

    public static boolean isFakeDead(UUID id) {
        return FAKE.containsKey(id);
    }

    public static void reset() {
        FAKE.clear();
        USED.clear();
    }
}
