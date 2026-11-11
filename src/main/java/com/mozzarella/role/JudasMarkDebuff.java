package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * 2.4.0：被噬影的次数带来的<b>虚弱</b>——永久缓慢与体力上限削减。
 *
 * <p>口径（用户原话）：1 次 → 永久缓慢 I、体力上限 −20%；2 次 → 缓慢 II、体力上限 −40%；
 * 3 次照旧致死（{@code judasMarksToKill}）。</p>
 *
 * <p><b>体力上限走宿主自己的倍率钩子</b>，不自己另算一套：客户端 HUD 的上限来自
 * {@code StaminaProvider#getMaxStamina} →{@code SRERole#getMaxSprintTime(Player)} ×
 * {@code ModEffects#getStaminaCapacityMultiplier(LivingEntity)}（已用类文件签名核实），
 * 所以 {@code JudasStaminaCapMixin} 只改后者的返回值，两端（HUD 与服务端的疾跑判定）同时生效。
 * 本类只负责"层数 → 百分比"这条纯函数，以及把层数记进服务端与客户端各自的表。</p>
 *
 * <p><b>为什么缓慢要记一张表</b>：{@code removeEffect(MobEffects.MOVEMENT_SLOWDOWN)} 摘的是整个效果栈，
 * 会连别人给的缓慢一起摘掉。记下"我们自己给过谁"，清理时只动这批人。</p>
 */
public final class JudasMarkDebuff {

    /** 我们自己施加过缓慢的玩家（用于跨局 / 死亡时精确清理）。 */
    private static final Map<UUID, Integer> appliedLevel = new HashMap<>();

    private JudasMarkDebuff() {
    }

    /**
     * 某个层数对应的体力上限削减百分比。
     *
     * <p>每层 {@code judasMarkStaminaPenaltyPercentPerMark}（默认 20），总额封顶
     * {@code judasMarkMaxStaminaPenaltyPercent}（默认 40），所以默认配置就是 1 层 20%、2 层 40%。</p>
     */
    public static int penaltyPercent(int marks) {
        if (marks <= 0) {
            return 0;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int per = Math.max(0, cfg.judasMarkStaminaPenaltyPercentPerMark);
        int total = per * Math.min(marks, 10);
        int cap = Math.max(0, Math.min(100, cfg.judasMarkMaxStaminaPenaltyPercent));
        return Math.min(total, cap);
    }

    /**
     * 体力上限的缩放系数（1.0 = 不变，0.8 = −20%）。
     *
     * <p>纯函数，<b>两端共用</b>：服务端传 {@code JudasShadow.markCount(uuid)}，
     * 客户端传 {@code JudasShadowClientState.marksOn(uuid)}，见 {@code JudasStaminaCapMixin}。</p>
     */
    public static float capacityFactor(int marks) {
        int pct = penaltyPercent(marks);
        if (pct <= 0) {
            return 1.0F;
        }
        return Math.max(0.05F, 1.0F - pct / 100.0F);
    }

    /**
     * 施加/刷新某一层数对应的虚弱。
     *
     * <p>缓慢用"1 小时"这种够长的有限时长实现"永久"——原版的无限时长常量在不同映射集里
     * 写法不一，本局最长也就几十分钟，一小时足够覆盖；死亡或跨局由 {@link #clear} 摘干净。</p>
     */
    public static void apply(ServerPlayer victim, int marks) {
        if (marks <= 0) {
            clear(victim);
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (cfg.judasMarkSlowEnabled) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    20 * 60 * 60, Math.min(4, marks - 1), true, true, true));
            appliedLevel.put(victim.getUUID(), marks);
        }
        // 上限变小之后把当前体力按新上限重发一次，免得血条停在旧上限上（客户端每帧按新上限截断）。
        syncStamina(victim);
    }

    /** 摘掉我们自己给的那份缓慢（层数清零、破盾致死、跨局重置时调）。 */
    public static void clear(Player victim) {
        if (victim == null) {
            return;
        }
        if (appliedLevel.remove(victim.getUUID()) != null) {
            victim.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
    }

    /** 跨局清理：把记过的每个在线玩家都摘一遍，然后清表。 */
    public static void clearAll(ServerLevel level) {
        if (level != null && level.getServer() != null) {
            for (UUID id : new java.util.ArrayList<>(appliedLevel.keySet())) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p != null) {
                    clear(p);
                } else {
                    appliedLevel.remove(id);
                }
            }
        }
        appliedLevel.clear();
    }

    /**
     * 把当前体力值重发本人，逼客户端 HUD 按新上限重画。
     *
     * <p>宿主的体力条是<b>客户端本地</b>算的（见 {@code TonoHannaFloat#syncStamina} 的注释），
     * 上限改了之后不发这一包，条子会停在旧比例上。</p>
     */
    private static void syncStamina(ServerPlayer victim) {
        if (victim.getServer() == null) {
            return;
        }
        float current = ((PlayerStaminaGetter) victim).starrailexpress$getStamina();
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(victim,
                new io.wifi.starrailexpress.network.packet.StaminaS2CPacket(current));
    }
}
