package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.SRENetworkMessageUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.noellesroles.init.ModEventsRegister;
import pro.fazeclan.river.stupid_express.modifier.refugee.cca.PlayerStatsBeforeRefugee;
import pro.fazeclan.river.stupid_express.modifier.refugee.cca.RefugeeComponent;

/**
 * 泽渡可可的【时间回溯】：她<b>魔女化期间死亡</b>时，把全场拨回魔女化开始的那一刻——
 * 这段时间里死掉的人全部复活，活着的人的位置、背包、金币、理智、盾也一并还原，
 * 局内时间跟着倒回去。只有可可自己回不来，她就此退场。
 *
 * <p>换句话说：<b>魔女化要么杀光全场，要么什么都没发生过。</b>投稿原案里回溯依赖月代雪 /
 * 二阶堂希罗两个还不存在的职业，现在改由她自己的死亡触发，不再依赖别人。</p>
 *
 * <p><b>照搬宿主【难民】词条变【亡命徒】那套</b>（{@code stupid_express.modifier.refugee}）：
 * 亡命徒时刻开始时快照全场，结束时把大家原样读档回来。快照/读档直接复用宿主的
 * {@link PlayerStatsBeforeRefugee}——傀儡位置优先、恢复后给一小段无敌帧、清掉不该带回来的
 * 棒球棒、给复活的人补 REPLAY 记录，这些坑宿主都替我们踩过了。</p>
 *
 * <p><b>回溯是同步做的</b>，不像宿主那样推迟一 tick：亡命徒是活人，宿主靠"场上还有亡命徒"
 * 把结算压住（见 {@code SREMurderGameMode#tick} 里那段亡命徒特判），慢一 tick 无所谓；
 * 我们这边可可已经死了，没有任何东西压结算——要是等到下一 tick，本 tick 末尾的胜负检查
 * 就可能因为"平民全灭"直接判杀手获胜并结束游戏，人复活了也来不及。</p>
 */
public final class CocoRewind {

    /** 魔女化那一刻，全场存活玩家的存档（不含可可自己）。 */
    private static final Map<UUID, PlayerStatsBeforeRefugee> SNAPSHOT = new HashMap<>();

    /** 这份快照属于谁。 */
    private static UUID witchId;

    /** 快照时的局内剩余时间，回溯时一并还原。 */
    private static int gameTimeAtWitch = -1;

    /**
     * 快照是否还有效。用它而不是 {@link CocoLogic#isWitchActive} 判定：超时那条路上
     * {@code tickWitch} 先清了魔女状态再调 {@code killPlayer}，等死亡事件传到这里时
     * 她已经"不是魔女"了，靠 isWitchActive 会漏掉整个超时分支。
     */
    private static boolean armed;

    private CocoRewind() {
    }

    public static void register() {
        OnPlayerDeath.EVENT.register(CocoRewind::onPlayerDeath);
    }

    /** 魔女化开始：把全场存下来。 */
    public static void snapshot(ServerPlayer coco, ServerLevel level) {
        SNAPSHOT.clear();
        witchId = coco.getUUID();
        gameTimeAtWitch = SREGameTimeComponent.KEY.get(level).getTime();
        armed = true;
        for (ServerPlayer p : level.players()) {
            if (p.getUUID().equals(witchId) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            SNAPSHOT.put(p.getUUID(), PlayerStatsBeforeRefugee.SaveFromPlayer(p, true));
        }
    }

    public static void reset() {
        SNAPSHOT.clear();
        witchId = null;
        gameTimeAtWitch = -1;
        armed = false;
    }

    // ==================== 触发 ====================

    private static void onPlayerDeath(Player victim, ResourceLocation reason) {
        if (!armed || witchId == null || !(victim instanceof ServerPlayer coco)) {
            return;
        }
        if (!witchId.equals(coco.getUUID())) {
            return;
        }
        // 不管回不回溯，这份快照都到此为止——她只死一次。
        armed = false;

        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!cfg.cocoRewindEnabled) {
            return;
        }
        if (CocoLogic.WITCH_TIMEOUT_DEATH_REASON.equals(reason) && !cfg.cocoRewindOnTimeout) {
            // 超时是她自己撑不住倒下的，可以配置成"不给回溯"——那些人就白死了。
            return;
        }
        rewind(coco);
    }

    // ==================== 回溯 ====================

    private static void rewind(ServerPlayer coco) {
        ServerLevel level = coco.serverLevel();
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
        RefugeeComponent refugee = RefugeeComponent.KEY.get(level);
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);

        // 复活的人身上那具尸体得跟着消失，否则场上会出现"活人 + 自己的尸体"。
        Map<UUID, PlayerBodyEntity> bodies = new HashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof PlayerBodyEntity body) {
                bodies.put(body.getPlayerUuid(), body);
            }
        }

        int revived = 0;
        for (ServerPlayer p : level.players()) {
            if (p.getUUID().equals(witchId)) {
                continue; // 可可自己不在快照里，也回不来
            }
            PlayerStatsBeforeRefugee data = SNAPSHOT.get(p.getUUID());
            if (data == null) {
                continue; // 魔女化之前就已经死了的人，回溯救不了
            }
            boolean wasDead = !GameUtils.isPlayerAliveAndSurvival(p);
            PlayerStatsBeforeRefugee.LoadToPlayer(p, data, gw.getRole(p), refugee, modifiers);
            // LoadToPlayer 只 sync 了商店与心情，盾是直接写字段的，这里补一发。
            SREArmorPlayerComponent.KEY.get(p).sync();
            PlayerBodyEntity body = bodies.get(p.getUUID());
            if (body != null) {
                body.remove(Entity.RemovalReason.DISCARDED);
            }
            if (wasDead) {
                revived++;
            }
        }

        // 局内时间也倒回去：魔女化烧掉的那几分钟不该算在大家头上。
        if (gameTimeAtWitch >= 0) {
            SREGameTimeComponent time = SREGameTimeComponent.KEY.get(level);
            time.setTime(gameTimeAtWitch);
        }
        gw.sync();
        // 复活之后还留在观战里的人（魔女化之前就死的）要重判一次观战惩罚。
        ModEventsRegister.reJudgeSpectatorsPenalty(level);

        CocoLogic.onRewind(coco);
        announce(level, revived);
        SNAPSHOT.clear();
    }

    /**
     * 广播一次回溯结果。
     *
     * <p>用户要求（本轮调整 6）：提示一律走<b>快捷栏</b>，不再占用主标题位置，与模组其它提示一致。
     * 原来主标题与副标题分两行发，这里合并成一条，避免同一件事刷两条；lang 键沿用原有的
     * {@code title.mozzarella.coco.rewind*}，不新增键。</p>
     */
    private static void announce(ServerLevel level, int revived) {
        Component subtitle = revived > 0
                ? Component.translatable("title.mozzarella.coco.rewind.subtitle", revived)
                : Component.translatable("title.mozzarella.coco.rewind.subtitle_none");
        Component line = Component.translatable("title.mozzarella.coco.rewind")
                .copy()
                .append(Component.literal("："))
                .append(subtitle)
                .withStyle(ChatFormatting.LIGHT_PURPLE);
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(line, true);
            p.playNotifySound(SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.7F, 1.4F);
        }
    }
}
