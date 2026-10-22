package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.config.NoellesRolesConfig;
import org.agmas.noellesroles.init.XiaoNaoHandler;

/**
 * 【洗脑·使用物品】的小脑归因（Stage 5）。
 *
 * <p>夏目强制他人右键手持物，若这一下打死了好人，责任不该落在被操控者身上——本类把宿主的
 * 小脑（误杀自尽）惩罚从<b>被操控者</b>转移到<b>施法者</b>：被操控者免罚，夏目当场陷入
 * 【魔法失控】，<b>等整段失控跑完（≈23 秒）才倒下</b>。</p>
 *
 * <p><b>挂载点</b>：宿主 {@code SRERole#canXiaonao(victim, killer, deathReason)}——返回 true 表示
 * 该 killer 本次免受小脑惩罚。{@code XiaoNaoHandler} 里它是<b>唯一</b>调用点，且排在游客 / 家族成员 /
 * 疯狂魔术师 / 复仇者正当复仇 / 巫毒 / {@code canBeXiaonao} 这一整串豁免<b>之后</b>，所以能走到这里
 * 就意味着宿主确实认定这是一次要罚的误杀，前置条件天然复用，不必自己复刻。只需再补宿主排在
 * 其后的两道判断：死亡原因在小脑白名单内、且配置开启了误杀惩罚。</p>
 *
 * <p>转移由 {@link com.mozzarella.mixin.XiaonaoBlameShiftMixin} 触发。</p>
 */
public final class NatsumeMindControl {

    /**
     * 操控窗口（tick）。{@code gameMode.useItem} 绝大多数情况同帧就出结果（左轮开枪立即结算），
     * 留 3 秒是为了兜住投掷物飞行这类延迟生效的手持物。
     */
    private static final int WINDOW_TICKS = 60;

    /** 夏目代罚的死亡原因。path 刻意不落在 {@code XiaoNaoHandler} 白名单内，避免二次触发小脑。 */
    public static final ResourceLocation BACKLASH_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "natsume_backlash");

    /** 被操控者 UUID → 操控者 UUID + 窗口失效时刻。 */
    private static final Map<UUID, Control> controlled = new HashMap<>();

    /** 待反噬倒下的施法者 UUID → 该倒下的服务器 gametime（= 失控跑完之时）。 */
    private static final Map<UUID, Long> pendingDeath = new HashMap<>();

    private record Control(UUID caster, long expireGameTime) {
    }

    private NatsumeMindControl() {
    }

    /** 【使用物品】开始操控前打标记。 */
    public static void mark(ServerPlayer caster, ServerPlayer target) {
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        controlled.put(target.getUUID(),
                new Control(caster.getUUID(), level.getGameTime() + WINDOW_TICKS));
    }

    /**
     * 尝试把本次小脑惩罚转移给施法者。
     *
     * @return true 表示已转移、被操控者应当免罚；false 表示与洗脑无关，照宿主原样处理。
     */
    public static boolean tryShiftBlame(Player killer, ResourceLocation deathReason) {
        if (!(killer instanceof ServerPlayer controlledPlayer)) {
            return false;
        }
        // 宿主排在 canXiaonao 之后的两道判断，这里补上，确保"宿主会罚"和"我们转移"完全同步。
        if (!NoellesRolesConfig.HANDLER.instance().accidentalKillPunishment
                || !XiaoNaoHandler.isXiaoNaoReason(deathReason)) {
            return false;
        }
        ServerPlayer caster = resolveCaster(controlledPlayer);
        if (caster == null) {
            return false;
        }
        // 一次操控只背一次锅。
        controlled.remove(controlledPlayer.getUUID());

        controlledPlayer.displayClientMessage(
                Component.translatable("message.mozzarella.natsume.blame_taken"), true);
        caster.displayClientMessage(
                Component.translatable("message.mozzarella.natsume.backlash"), true);

        // 失控先完整跑完（整段音频 + 乱切栏乱用物品乱换皮肤），跑完才倒下。
        // 已在待死状态时不重播、也不重置死期——避免连续误杀反而给自己续命。
        if (!pendingDeath.containsKey(caster.getUUID()) && caster.level() instanceof ServerLevel casterLevel) {
            NatsumeMagicOutOfControl.activate(caster);
            pendingDeath.put(caster.getUUID(),
                    casterLevel.getGameTime() + NatsumeMagicOutOfControl.DURATION_TICKS);
        }
        return true;
    }

    /** 推进待死队列：失控跑完就倒下。挂在 END_SERVER_TICK。 */
    public static void serverTick(MinecraftServer server) {
        if (pendingDeath.isEmpty()) {
            return;
        }
        List<UUID> done = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : pendingDeath.entrySet()) {
            ServerPlayer caster = server.getPlayerList().getPlayer(e.getKey());
            // 中途已经死了 / 掉线 / 对局结束：反噬无从谈起，直接作废。
            if (caster == null || !(caster.level() instanceof ServerLevel level)
                    || !GameUtils.isPlayerAliveAndSurvival(caster)
                    || !SREGameWorldComponent.KEY.get(level).isRunning()) {
                done.add(e.getKey());
                continue;
            }
            if (level.getGameTime() >= e.getValue()) {
                GameUtils.killPlayer(caster, true, null, BACKLASH_DEATH_REASON);
                done.add(e.getKey());
            }
        }
        for (UUID id : done) {
            pendingDeath.remove(id);
        }
    }


    /** 取仍在窗口内、且存活可承担的施法者。 */
    private static ServerPlayer resolveCaster(ServerPlayer controlledPlayer) {
        Control control = controlled.get(controlledPlayer.getUUID());
        if (control == null || !(controlledPlayer.level() instanceof ServerLevel level)) {
            return null;
        }
        if (level.getGameTime() > control.expireGameTime()) {
            controlled.remove(controlledPlayer.getUUID());
            return null;
        }
        ServerPlayer caster = controlledPlayer.getServer().getPlayerList().getPlayer(control.caster());
        if (caster == null || !GameUtils.isPlayerAliveAndSurvival(caster)) {
            return null;
        }
        return caster;
    }

    /** 开局清理跨局残留。 */
    public static void reset() {
        controlled.clear();
        pendingDeath.clear();
    }
}
