package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.HiroSightPayload;
import com.mozzarella.role.NikaidoHiroRole;

import io.wifi.starrailexpress.client.SREClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 2.4.1【存活状况查询】的客户端一半：**看**这个动作只能在渲染侧判定。
 *
 * <p>每 5 刻扫一次视野：</p>
 * <ul>
 *   <li>看见一具尸体（{@code PlayerBodyEntity}，<b>真尸与假尸都算</b>）→ 上报"我目击了 X 的尸体"。
 *       宿主亡语杀手那具假尸体是客户端临时造的、服务端根本不知道它存在（见 {@code MiriaCorpseSkinMixin}），
 *       所以这条必须在客户端做；报上去之后服务端再按阵营筛（杀手与杀手方中立不算数）。</li>
 *   <li>希罗本人看见某位玩家<b>还活着</b> → 上报"解除骷髅头"。这也是需求里
 *       "假尸体报了死后，看见真人了就撤掉"的那条。</li>
 * </ul>
 *
 * <p>"看见"的判据：距离在 {@code hiroSkullSightRange}（默认 16 格）内、目标落在视线正前方约 30° 的
 * 锥形里、且中间没有方块遮挡（{@code level.clip} 走 MISS）。</p>
 */
public final class HiroSightWatcher {

    /** 扫描间隔（刻）。 */
    private static final int SCAN_INTERVAL = 5;
    /** 同一条结论的重发间隔（刻）——避免每 5 刻刷一条包。 */
    private static final int RESEND_INTERVAL = 100;
    /** 视线锥：点积阈值，0.86 ≈ 30°。 */
    private static final double CONE_DOT = 0.86;

    /** 上次上报时刻：键 = 目标 UUID + 是否存活。 */
    private static final Map<String, Long> lastSent = new HashMap<>();

    private HiroSightWatcher() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(HiroSightWatcher::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.screen != null) {
            return;
        }
        if (mc.level.getGameTime() % SCAN_INTERVAL != 0) {
            return;
        }
        if (mc.player.isSpectator() || !mc.player.isAlive()) {
            return;
        }
        boolean hiro = SREClient.gameComponent != null
                && NikaidoHiroRole.isNikaidoHiro(SREClient.gameComponent.getRole(mc.player));
        double range = Math.max(1, MozzarellaConfig.get().hiroSkullSightRange);

        UUID corpseOwner = null;
        UUID aliveSeen = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isRemoved() || e == mc.player) {
                continue;
            }
            if (e instanceof io.wifi.starrailexpress.content.entity.PlayerBodyEntity body) {
                if (corpseOwner == null && canSee(mc, body, range)) {
                    corpseOwner = body.getPlayerUuid();
                }
            } else if (hiro && aliveSeen == null && e instanceof Player other
                    && other.isAlive() && canSee(mc, other, range)) {
                aliveSeen = other.getUUID();
            }
        }
        if (corpseOwner != null) {
            report(mc, corpseOwner, false);
        }
        if (aliveSeen != null) {
            report(mc, aliveSeen, true);
        }
    }

    private static void report(Minecraft mc, UUID target, boolean alive) {
        String key = target + (alive ? ":alive" : ":dead");
        long now = mc.level.getGameTime();
        Long last = lastSent.get(key);
        if (last != null && now - last < RESEND_INTERVAL) {
            return;
        }
        lastSent.put(key, now);
        ClientPlayNetworking.send(new HiroSightPayload(target, alive));
    }

    /** 目标是否真的"在眼前"：距离 + 视野锥 + 无方块遮挡。 */
    private static boolean canSee(Minecraft mc, Entity target, double range) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 mid = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        if (eye.distanceToSqr(mid) > range * range) {
            return false;
        }
        Vec3 dir = mid.subtract(eye);
        if (dir.lengthSqr() < 1.0E-6) {
            return true;
        }
        if (mc.player.getViewVector(1.0F).dot(dir.normalize()) < CONE_DOT) {
            return false;
        }
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, mid,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** 断线 / 换局清表。 */
    public static void clear() {
        lastSent.clear();
    }
}
