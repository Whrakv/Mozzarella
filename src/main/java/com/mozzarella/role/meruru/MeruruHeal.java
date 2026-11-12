package com.mozzarella.role.meruru;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.HikamiMeruruRole;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 【主动·治疗】冰上梅露露对一名玩家长按技能键：同时为自己与目标恢复理智，
 * 任意一方移动即中断，效果结束后进冷却。
 *
 * <p>数值全在配置里：{@code meruruHealPercent}（恢复量，相对 {@code getMoodMax()}）、
 * {@code meruruHealSeconds}（恢复多久走完）、{@code meruruHealCooldownSeconds}、
 * {@code meruruHealRange}。</p>
 *
 * <p>移动判定：技能开始那一刻记下双方位置，之后每 tick 比一次，任一方的水平+垂直位移
 * 超过 {@link #MOVE_EPSILON} 格即视为"移动了"并中断——客户端不需要额外发包，
 * 位置本来就是服务端权威数据。</p>
 */
public final class MeruruHeal {

    /** 技能定义 id（lang 键 {@code skill.mozzarella.meruru.heal}）。 */
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meruru_heal");

    /** 位移超过这么多格就算"移动了"。0.05 格＝不到一个像素格，正常站着不动不会误判。 */
    private static final double MOVE_EPSILON = 0.05;

    /** 一条正在进行的治疗。 */
    private static final class Channel {
        final UUID target;
        final double selfX, selfY, selfZ;
        final double targetX, targetY, targetZ;
        final float perTick;
        /** 目标侧每刻恢复量（按目标自己的理智上限算，可能和施法者不同）。 */
        float perTickTarget;
        int ticksLeft;

        Channel(UUID target, ServerPlayer self, ServerPlayer other, float perTick, int ticks) {
            this.target = target;
            this.selfX = self.getX();
            this.selfY = self.getY();
            this.selfZ = self.getZ();
            this.targetX = other.getX();
            this.targetY = other.getY();
            this.targetZ = other.getZ();
            this.perTick = perTick;
            this.ticksLeft = ticks;
        }
    }

    /** 施法者 → 进行中的治疗。 */
    private static final Map<UUID, Channel> active = new HashMap<>();

    private MeruruHeal() {
    }

    public static void register(SRERole meruru) {
        RoleSkill.register(meruru, RoleSkill.skill(
                ID,
                "skill.mozzarella.meruru.heal",
                MeruruHeal::onUse)
                .withTarget()                 // 需要一个目标玩家
                .continuous(1)                // 长按期间每刻回调一次 HOLD
                .cooldownTicks(0)             // 冷却由收尾时自己写（按秒配置）
                .showOnHud(true)
                .build());

        // 到点、被打断的兜底清理（玩家掉线 / 目标死亡等 tick 不再回调的情况）
        ServerTickEvents.END_SERVER_TICK.register(MeruruHeal::tickSweep);
    }

    /** 技能按键回调：PRESS 起手、HOLD 推进、RELEASE 收尾。 */
    private static boolean onUse(RoleSkill.RoleSkillContext context) {
        ServerPlayer caster = context.player();
        if (caster == null) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        switch (context.phase()) {
            case PRESS -> {
                ServerPlayer target = context.getTargetAsPlayer();
                if (target == null || target == caster) {
                    context.displayNoTargetMessage();
                    return false;
                }
                if (!GameUtils.isPlayerAliveAndSurvival(target)
                        || caster.distanceTo(target) > Math.max(1, cfg.meruruHealRange)) {
                    context.displayNoTargetMessage();
                    return false;
                }
                SREPlayerMoodComponent selfMood = SREPlayerMoodComponent.KEY.get(caster);
                SREPlayerMoodComponent targetMood = SREPlayerMoodComponent.KEY.get(target);
                if (selfMood == null || targetMood == null) {
                    return false;
                }
                int ticks = Math.max(1, cfg.meruruHealSeconds * 20);
                // 双方各自恢复"自己上限"的 meruruHealPercent%
                float selfTotal = selfMood.getMoodMax() * cfg.meruruHealPercent / 100.0F;
                float targetTotal = targetMood.getMoodMax() * cfg.meruruHealPercent / 100.0F;
                // 每条通道按"施法者上限"算一个统一速率，目标侧按自己的上限等比例换
                float perTick = selfTotal / ticks;
                Channel channel = new Channel(target.getUUID(), caster, target, perTick, ticks);
                // 目标侧速率可能不同（理智上限不同），单独记一份
                channel.perTickTarget = targetTotal / ticks;
                active.put(caster.getUUID(), channel);
                caster.displayClientMessage(
                        Component.translatable("message.mozzarella.meruru.heal_start",
                                target.getGameProfile().getName()),
                        true);
                return true;
            }
            case HOLD -> {
                Channel channel = active.get(caster.getUUID());
                return channel != null && advance(caster, channel);
            }
            case RELEASE -> {
                stop(caster, "message.mozzarella.meruru.heal_stopped", true);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** 推进一刻；返回 false 表示这一枪该结束了（被打断）。 */
    private static boolean advance(ServerPlayer caster, Channel channel) {
        ServerPlayer target = caster.getServer() == null ? null
                : caster.getServer().getPlayerList().getPlayer(channel.target);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(caster)
                || !GameUtils.isPlayerAliveAndSurvival(target)) {
            stop(caster, "message.mozzarella.meruru.heal_stopped", true);
            return false;
        }
        if (moved(caster, channel.selfX, channel.selfY, channel.selfZ)
                || moved(target, channel.targetX, channel.targetY, channel.targetZ)) {
            stop(caster, "message.mozzarella.meruru.heal_interrupted", true);
            return false;
        }
        SREPlayerMoodComponent selfMood = SREPlayerMoodComponent.KEY.get(caster);
        SREPlayerMoodComponent targetMood = SREPlayerMoodComponent.KEY.get(target);
        if (selfMood != null) {
            selfMood.addMood(channel.perTick);
        }
        if (targetMood != null) {
            targetMood.addMood(channel.perTickTarget);
        }
        channel.ticksLeft--;
        if (channel.ticksLeft <= 0) {
            stop(caster, "message.mozzarella.meruru.heal_done", true);
            return false;
        }
        return true;
    }

    private static boolean moved(ServerPlayer player, double x, double y, double z) {
        double dx = player.getX() - x;
        double dy = player.getY() - y;
        double dz = player.getZ() - z;
        return dx * dx + dy * dy + dz * dz > MOVE_EPSILON * MOVE_EPSILON;
    }

    /** 收尾：清通道、给冷却、播一句提示。 */
    private static void stop(ServerPlayer caster, String messageKey, boolean cooldown) {
        if (active.remove(caster.getUUID()) == null) {
            return;
        }
        if (cooldown) {
            int ticks = Math.max(0, MozzarellaConfig.get().meruruHealCooldownSeconds) * 20;
            if (ticks > 0) {
                io.wifi.starrailexpress.cca.SREAbilityPlayerComponent ability =
                        io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(caster);
                if (ability != null) {
                    ability.setSkillCooldown(ID, ticks);
                }
            }
        }
        caster.displayClientMessage(Component.translatable(messageKey), true);
    }

    /** 掉线 / 死亡 / 换局的兜底：把没人推进的通道清掉。 */
    private static void tickSweep(net.minecraft.server.MinecraftServer server) {
        if (active.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Channel> entry : new java.util.ArrayList<>(active.entrySet())) {
            ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
            ServerPlayer target = server.getPlayerList().getPlayer(entry.getValue().target);
            if (caster == null || target == null
                    || !GameUtils.isPlayerAliveAndSurvival(caster)
                    || !GameUtils.isPlayerAliveAndSurvival(target)
                    || !HikamiMeruruRole.isMeruru(caster)) {
                active.remove(entry.getKey());
            }
        }
    }
}
