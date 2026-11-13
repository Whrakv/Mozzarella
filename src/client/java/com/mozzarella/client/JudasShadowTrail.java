package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.JudasShadowClientState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/**
 * 2.4.0：遁影状态的<b>拖尾</b>——沿上一刻到这一刻的位移撒一串墨色粒子。
 *
 * <p>纯客户端，不需要任何新网络包：谁在遁影已经由 {@code JudasShadowStatePayload} 广播、
 * 记在 {@link JudasShadowClientState} 里。粒子走 {@code level.addParticle}，
 * 与原版粒子同一条渲染路径（带深度测试，被墙挡住就看不见），
 * 也就是"遁影不可隔墙目击"这条在拖尾上同样成立。</p>
 *
 * <p>按 tick 生成而不是按帧：挂渲染事件会随帧率翻倍出粒子，
 * 挂客户端 tick 才与对局节奏一致（同 {@code JudasShadowRenderer#spawnWisps} 的口径）。</p>
 */
public final class JudasShadowTrail {

    /** 每个人上一刻的位置。不在遁影里就清掉。 */
    private static final Map<UUID, Vec3> lastPos = new HashMap<>();

    /** 位移小于这个距离就不撒（站着不动不该拖尾）。 */
    private static final double MIN_STEP = 0.05;

    private JudasShadowTrail() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(JudasShadowTrail::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || JudasShadowClientState.all().isEmpty()) {
            lastPos.clear();
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        for (AbstractClientPlayer player : mc.level.players()) {
            UUID id = player.getUUID();
            if (!JudasShadowClientState.isInShadow(id)) {
                lastPos.remove(id);
                continue;
            }
            Vec3 now = player.position();
            Vec3 last = lastPos.put(id, now);
            if (last == null || !cfg.judasShadowTrailEnabled) {
                continue;
            }
            double step = now.distanceTo(last);
            if (step < MIN_STEP) {
                continue;
            }
            int samples = Math.max(1, cfg.judasShadowTrailDensity);
            for (int i = 1; i <= samples; i++) {
                double t = (double) i / (samples + 1);
                double x = last.x + (now.x - last.x) * t;
                double y = last.y + (now.y - last.y) * t + 0.1;
                double z = last.z + (now.z - last.z) * t;
                // 墨汁做主体，烟做极淡的尾巴；速度给 0，让它原地散开而不是飞走。
                mc.level.addParticle(ParticleTypes.SQUID_INK, x, y, z, 0.0, 0.01, 0.0);
            }
        }
    }
}
