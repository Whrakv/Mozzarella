package com.mozzarella.role.meruru;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.HikamiMeruruRole;

import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 【被动·魔女体质】：被击杀时不会真正死去，而是留下一具<b>假尸体</b>，一段时间后原地复活；
 * 假死期间再挨一下才真死。每局次数可配（默认 1）。
 *
 * <h3>为什么走"真死一次 + 改造尸体"</h3>
 * <p>用户裁定：假尸体判定<b>向亡语杀手看齐</b>，只有复活机制不同。宿主的亡语杀手是
 * "玩家真的死了、客户端临时造一具假尸体"（{@code InsaneKillerRenderMixin}），所以这里
 * <b>不拦死亡</b>——让她照常死一次，宿主于是照常给杀手 100 金币、照常给对局加时、照常生成尸体。
 * 我们只做两件宿主没做的事：</p>
 * <ol>
 *   <li>把那具尸体就地改造成<b>假尸体</b>：{@code isFakeBody=true}、{@code nonInteractable=true}、
 *       {@code vultured=true}、死因换成"她还活着"。宿主与各验尸职业本来就按这些标志跳过尸体，
 *       所以"验尸官看到她还活着 / 秃鹫啃不了 / 殡仪员拿不到物品"<b>不用改别人的代码</b>。</li>
 *   <li>计时复活：{@code meruruFakeParticleSeconds} 秒后在尸体位置冒少量绿色粒子，
 *       {@code meruruReviveSeconds} 秒后 {@code GameUtils.revivePlayer} 原地站起来。</li>
 * </ol>
 *
 * <h3>假死期间的三件事</h3>
 * <ul>
 *   <li><b>不能动</b>：她此刻是死亡态（旁观者能飞），所以每 tick 把她<b>钉回</b>尸体位置；</li>
 *   <li><b>不能说话</b>：套宿主的 {@code VOICE_SILENCE}（语音）+ 服务端聊天拦截；</li>
 *   <li><b>结算</b>：只要她还在假死，杀手的"消灭所有平民"胜利被判成 {@code NONE}
 *       （{@code AllowGameEnd.EVENT_END}）。独立获胜中立不挂这里，按用户口径照常能赢。</li>
 * </ul>
 */
public final class MeruruFakeDeath {

    /** 假尸体的死因标记：验尸职业读到它就会显示"她还活着"。 */
    public static final ResourceLocation ALIVE_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hikami_meruru_alive");

    /** 找尸体时的搜索半径（格）。宿主把尸体生成在倒下位置脚边，3 格足够。 */
    private static final double CORPSE_SEARCH_RADIUS = 3.0;

    /** 一条正在进行的假死。 */
    private static final class FakeDead {
        final Vec3 at;
        final long particleAt;
        final long reviveAt;

        FakeDead(Vec3 at, long particleAt, long reviveAt) {
            this.at = at;
            this.particleAt = particleAt;
            this.reviveAt = reviveAt;
        }
    }

    /** 玩家 → 当前假死状态。 */
    private static final Map<UUID, FakeDead> FAKE = new HashMap<>();
    /** 本局已经用掉几次【魔女体质】。 */
    private static final Map<UUID, Integer> USED = new HashMap<>();

    private MeruruFakeDeath() {
    }

    public static void register() {
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof ServerPlayer sp) {
                onDeath(sp);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(MeruruFakeDeath::tick);

        // 她假死期间，杀手的"消灭所有平民"胜利不成立。
        io.wifi.starrailexpress.event.AllowGameEnd.EVENT_END.register(
                (level, status, forced) -> {
                    if (status == GameUtils.WinStatus.KILLERS && !FAKE.isEmpty()) {
                        return GameUtils.WinStatus.NONE;
                    }
                    return GameUtils.WinStatus.NOT_MODIFY;
                });

        // 假死期间禁言（文字聊天；语音靠 VOICE_SILENCE 效果）
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
                !(FAKE.containsKey(sender.getUUID())
                        && MozzarellaConfig.get().meruruFakeFreeze));

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset());
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> reset());
    }

    // ==================== 死亡 → 假死 ====================

    private static void onDeath(ServerPlayer victim) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!HikamiMeruruRole.isMeruru(victim) || FAKE.containsKey(victim.getUUID())) {
            return;
        }
        int used = USED.getOrDefault(victim.getUUID(), 0);
        if (used >= Math.max(1, cfg.meruruWitchBodyUses)) {
            return; // 次数用完：这次就是真死
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        PlayerBodyEntity corpse = findCorpse(level, victim);
        Vec3 at = corpse != null ? corpse.position() : victim.position();

        // 把这具真尸体改造成假尸体：宿主与各验尸职业都按这些标志跳过它。
        if (corpse != null) {
            PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(corpse);
            if (comp != null) {
                comp.isFakeBody = true;
                comp.vultured = true;
                comp.setNonInteractable(true);
                comp.setDeathReason(ALIVE_DEATH_REASON.toString());
            }
        }

        long now = level.getGameTime();
        long particleAt = now + Math.max(0, cfg.meruruFakeParticleSeconds) * 20L;
        long reviveAt = now + Math.max(1, cfg.meruruReviveSeconds) * 20L;
        FAKE.put(victim.getUUID(), new FakeDead(at, particleAt, reviveAt));
        USED.put(victim.getUUID(), used + 1);

        victim.displayClientMessage(Component
                .translatable("message.mozzarella.meruru.fake_death", cfg.meruruReviveSeconds)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    // ==================== 每 tick：粒子 / 钉位置 / 复活 ====================

    private static void tick(MinecraftServer server) {
        if (FAKE.isEmpty()) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        for (UUID id : new java.util.ArrayList<>(FAKE.keySet())) {
            FakeDead state = FAKE.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                FAKE.remove(id);
                continue;
            }
            long now = player.level().getGameTime();

            // 1) 假死期间：钉位置 + 禁言效果续期
            if (cfg.meruruFakeFreeze) {
                if (player.distanceToSqr(state.at) > 0.25) {
                    player.teleportTo(state.at.x, state.at.y, state.at.z);
                }
                player.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, 40, 0, false, false, false));
                player.addEffect(new MobEffectInstance(ModEffects.USED_BANED, 40, 0, false, false, false));
            }

            // 2) 绿色粒子
            if (now >= state.particleAt && player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        state.at.x, state.at.y + 0.3, state.at.z, 4, 0.35, 0.2, 0.35, 0.0);
            }

            // 3) 到点复活
            if (now >= state.reviveAt) {
                revive(player, state);
            }
        }
    }

    private static void revive(ServerPlayer player, FakeDead state) {
        FAKE.remove(player.getUUID());
        if (player.level() instanceof ServerLevel level) {
            PlayerBodyEntity corpse = findCorpse(level, player);
            if (corpse != null) {
                corpse.discard(); // 复活时清掉假尸体
            }
        }
        GameUtils.revivePlayer(player, state.at.x, state.at.y, state.at.z);
        player.setHealth(player.getMaxHealth());
        player.removeEffect(ModEffects.VOICE_SILENCE);
        player.removeEffect(ModEffects.USED_BANED);
        player.displayClientMessage(Component
                .translatable("message.mozzarella.meruru.revived")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    // ==================== 工具 ====================

    /** 找这名玩家最近的那具尸体（宿主把尸体生成在倒下位置脚边）。 */
    private static PlayerBodyEntity findCorpse(ServerLevel level, ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(CORPSE_SEARCH_RADIUS);
        PlayerBodyEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (net.minecraft.world.entity.Entity entity : level.getEntities(
                io.wifi.starrailexpress.index.TMMEntities.PLAYER_BODY, box, e -> true)) {
            if (!(entity instanceof PlayerBodyEntity body)) {
                continue;
            }
            if (!player.getUUID().equals(body.getPlayerUuid())) {
                continue;
            }
            double dist = body.distanceToSqr(player);
            if (dist < bestDist) {
                bestDist = dist;
                best = body;
            }
        }
        return best;
    }

    /** 她此刻是否处于假死状态（供结算与调试用）。 */
    public static boolean isFakeDead(UUID id) {
        return FAKE.containsKey(id);
    }

    /** 开局 / 结算清理。 */
    public static void reset() {
        FAKE.clear();
        USED.clear();
    }
}
