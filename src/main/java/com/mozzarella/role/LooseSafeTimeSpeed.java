package com.mozzarella.role;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 亡命凑so / 恋跳·古明地恋：安全时间内持续获得【速度 III】（1.13.0.2）。
 *
 * <p>用途：安全时间内迅速分散到自己期望的地点。宿主在开局
 * {@code GameUtils.addItemCooldowns} 里给全场玩家挂上不可见的 {@code SAFE_TIME} 效果
 * （时长 = 开局安全时间），安全时间结束该效果自然消失，无需额外收尾。</p>
 *
 * <p>挂在 {@code END_SERVER_TICK}：只要玩家仍处于安全时间内、且当前身份是上述两个亡命职业
 * 之一，就保证身上有速度 III，时长与 {@code SAFE_TIME} 的剩余时长对齐（落后才补挂，
 * 避免每 tick 无谓发包）；安全时间结束（{@code SAFE_TIME} 消失）后不再干预，速度随之自然到期。</p>
 */
public final class LooseSafeTimeSpeed {

    /** 速度 III = amplifier 2。 */
    private static final int SPEED_AMPLIFIER = 2;

    private LooseSafeTimeSpeed() {
    }

    /** 由 {@code MozzarellaMod#registerLooseModes} 注册到 END_SERVER_TICK，每 5 tick 轮询一次。 */
    public static void serverTick(MinecraftServer server) {
        // 1.13.0.4 优化：安全时间以秒计、效果"落后才补挂"，5 tick（0.25s）轮询最坏只晚一个采样
        // 周期纠正，玩家无感知；省掉其余 4/5 的 tick 开销。
        if (server.getTickCount() % 5 != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null || !game.isRunning()) {
                continue;
            }
            // 这两个亡命职业只出现在各自的亡命模式里：先按模式挡掉普通对局，
            // 普通对局（最常见的运行状态）连每玩家 getRole 都不用做。
            io.wifi.starrailexpress.api.GameMode mode = game.getGameMode();
            if (mode != com.mozzarella.role.LooseSoyokokodaGameMode.instance
                    && mode != com.mozzarella.role.LooseKoishiGameMode.instance) {
                continue;
            }
            for (ServerPlayer player : level.players()) {
                SRERole role = game.getRole(player);
                if (!LooseSoyokokodaRole.isLooseSoyokokoda(role)
                        && !LooseKoishiRole.isLooseKoishi(role)) {
                    continue;
                }
                MobEffectInstance safe = player.getEffect(ModEffects.SAFE_TIME);
                if (safe == null) {
                    continue; // 安全时间已结束（或还没开始）
                }
                MobEffectInstance speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
                if (speed != null && speed.getAmplifier() == SPEED_AMPLIFIER
                        && speed.getDuration() >= safe.getDuration()) {
                    continue; // 速度 III 仍与安全时间同步（或更久），无需动作
                }
                // 新挂 / 落后于安全时间 → 按 SAFE_TIME 当前剩余时长补挂（+1 防边界闪烁）
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                        safe.getDuration() + 1, SPEED_AMPLIFIER, false, false, true));
            }
        }
    }
}
