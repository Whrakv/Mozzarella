package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 雾影的「注视」判定——恐惧值、理智衰落、强制转头、精神错乱四处共用同一套口径。
 *
 * <p>判定三件事：<b>距离</b>（默认 6 格）、<b>朝向</b>（视线向量点积超过阈值，默认 0.3 ≈ 前方 145° 锥，
 * 与古明地恋一致）、<b>无遮挡</b>（视觉射线，玻璃不算挡）。三项全部可配。</p>
 *
 * <p>射线检测直接复用 {@link KoishiVision#hasVisualLineOfSight}，两个职业保持同一口径；
 * 唯一不同的是这里的角度阈值走配置，所以自己算点积。</p>
 *
 * <p>裁定 3：<b>隐形时的注视不算</b>。这条不在本类里判——本类只回答"几何上看没看着"，
 * 要不要计数由 {@link FogShadowLogic} 按显形状态决定。</p>
 */
public final class FogShadowGaze {

    private FogShadowGaze() {
    }

    /** 配置里的角度阈值（存的是 ×100 的整数）。 */
    public static double dotThreshold() {
        return MozzarellaConfig.get().fogShadowGazeDotPercent / 100.0;
    }

    /** {@code observer} 是否正朝向 {@code target}（不含距离与遮挡）。 */
    public static boolean isFacing(Entity observer, Entity target) {
        Vec3 toTarget = new Vec3(
                target.getX() - observer.getX(),
                target.getEyeY() - observer.getEyeY(),
                target.getZ() - observer.getZ());
        if (toTarget.lengthSqr() < 1.0E-6) {
            return true; // 重叠在一起，算看着
        }
        return observer.getViewVector(1.0F).dot(toTarget.normalize()) > dotThreshold();
    }

    /**
     * {@code observer} 此刻是否"注视"着 {@code target}：距离 + 朝向 + 无遮挡。
     *
     * <p>先比距离再做射线——{@code level.clip} 的开销随距离线性增长，不预筛等于对全场拉长射线。</p>
     */
    public static boolean isGazing(Entity observer, Entity target, double range) {
        if (observer == target) {
            return false;
        }
        if (observer.distanceToSqr(target) > range * range) {
            return false;
        }
        if (!isFacing(observer, target)) {
            return false;
        }
        return !MozzarellaConfig.get().fogShadowGazeOcclusionCheck
                || KoishiVision.hasVisualLineOfSight(observer, target);
    }

    /**
     * 收集正在注视 {@code target} 的<b>平民阵营 / 警长阵营</b>存活玩家。
     *
     * <p>警长阵营在宿主里同样是 {@code isInnocent == true}（见 {@code TMMRoles.VIGILANTE}），
     * 所以一个 {@code isInnocent} 就把两个阵营都圈进来了；再排掉"偏好人的中立"以免误伤。</p>
     */
    public static List<ServerPlayer> gazers(ServerPlayer target, double range) {
        List<ServerPlayer> result = new ArrayList<>();
        if (target.getServer() == null) {
            return result;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        if (game == null) {
            return result;
        }
        for (ServerPlayer observer : target.getServer().getPlayerList().getPlayers()) {
            if (observer == target || observer.level() != target.level()) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(observer)) {
                continue;
            }
            SRERole role = game.getRole(observer);
            if (role == null || !role.isInnocent() || role.isNeutrals()) {
                continue;
            }
            if (isGazing(observer, target, range)) {
                result.add(observer);
            }
        }
        return result;
    }

    /**
     * 收集在 {@code fogShadow} <b>视野内</b>的存活玩家（观察者是雾影自己）。
     * 用于【精神错乱】与显形时的强制转头——和上面反过来，看的是雾影在看谁。
     */
    public static List<ServerPlayer> playersInView(ServerPlayer fogShadow, double range) {
        List<ServerPlayer> result = new ArrayList<>();
        if (fogShadow.getServer() == null) {
            return result;
        }
        for (ServerPlayer other : fogShadow.getServer().getPlayerList().getPlayers()) {
            if (other == fogShadow || other.level() != fogShadow.level()) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (isGazing(fogShadow, other, range)) {
                result.add(other);
            }
        }
        return result;
    }
}
