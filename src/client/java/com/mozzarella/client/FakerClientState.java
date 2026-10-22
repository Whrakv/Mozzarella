package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 伪造家在本地客户端上的三份状态。三者都是"只影响画面"的东西，服务端只负责发通知：
 *
 * <ul>
 *   <li><b>持枪伪装</b>：谁在别人眼里还举着左轮（{@code FakerGunDisguisePayload}）；</li>
 *   <li><b>换皮</b>：谁被【欺诈】换成了另一张脸（{@code FakerSkinSwapPayload}）；</li>
 *   <li><b>盯脸惩罚</b>：本地玩家打了假人之后被拉近视野、锁死朝向的那 1.5 秒
 *       （{@code FakerStarePayload}）。</li>
 * </ul>
 */
public final class FakerClientState {

    /**
     * 第 205 项（用户 10/1）：本地观察者是不是"旁观者 / 创造模式"——这两种人**总是**看得见
     * 假玩家（痕迹与伪造家的假人）的轮廓，不受"直觉开关"限制。
     *
     * <p>宿主对这两种观察者不给直觉高亮（直觉关着），于是他们此前什么都看不到；
     * 死亡后的旁观者与创造模式本来就不在局内，看得见不会破坏任何玩法。</p>
     */
    public static boolean viewerAlwaysSeesFakePlayers() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.player != null
                && (mc.player.isSpectator() || mc.player.isCreative());
    }

    /** 玩家 UUID → 持枪伪装剩余刻数。 */
    private static final Map<UUID, Integer> gunDisguise = new HashMap<>();
    /** 玩家 UUID → {顶着谁的皮肤, 剩余刻数}。 */
    private static final Map<UUID, SkinSwap> skinSwap = new HashMap<>();

    private record SkinSwap(UUID skinOwner, int ticks) {
    }

    /** 盯脸惩罚：目标实体 id 与剩余刻数。ticks <= 0 表示没在受罚。 */
    private static int stareEntityId = -1;
    private static int stareTicks = 0;

    private FakerClientState() {
    }

    // ==================== 收包入口 ====================

    public static void setGunDisguise(UUID player, int ticks) {
        if (ticks <= 0) {
            gunDisguise.remove(player);
        } else {
            gunDisguise.put(player, ticks);
        }
    }

    public static void setSkinSwap(UUID player, UUID skinOwner, int ticks) {
        if (ticks <= 0 || skinOwner == null) {
            skinSwap.remove(player);
        } else {
            skinSwap.put(player, new SkinSwap(skinOwner, ticks));
        }
    }

    public static void setStare(int entityId, int ticks) {
        if (ticks <= 0) {
            stareEntityId = -1;
            stareTicks = 0;
        } else {
            stareEntityId = entityId;
            stareTicks = ticks;
        }
    }

    // ==================== 查询 ====================

    public static boolean hasGunDisguise(UUID player) {
        return gunDisguise.containsKey(player);
    }

    /** 该玩家现在该顶着谁的皮肤；没被换皮则返回 null。 */
    public static PlayerSkin swappedSkin(UUID player) {
        SkinSwap swap = skinSwap.get(player);
        if (swap == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return null;
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(swap.skinOwner());
        return info == null ? null : info.getSkin();
    }

    public static boolean isStaring() {
        return stareTicks > 0;
    }

    /** 受罚期间的视野缩放倍数；没受罚时返回 1。 */
    public static float stareZoom() {
        if (stareTicks <= 0) {
            return 1.0f;
        }
        return Math.max(1.0f, MozzarellaConfig.get().fakerStareZoomPercent / 100.0f);
    }

    // ==================== 每客户端 tick ====================

    /**
     * 倒计时 + 把本地玩家的视线钉在假人脸上。
     *
     * <p>朝向在本地直接改而不是等服务端同步：这惩罚只有 1.5 秒，走一个网络往返就已经甩掉大半，
     * 会顿成幻灯片。宿主死亡惩罚的 {@code limitCameraUUID} 是服务端逐 tick 拽，
     * 那是长时间的观察限制，容得下延迟，这里容不下。</p>
     */
    public static void clientTick(Minecraft mc) {
        gunDisguise.replaceAll((id, ticks) -> ticks - 1);
        gunDisguise.values().removeIf(ticks -> ticks <= 0);
        skinSwap.replaceAll((id, swap) -> new SkinSwap(swap.skinOwner(), swap.ticks() - 1));
        skinSwap.values().removeIf(swap -> swap.ticks() <= 0);

        if (stareTicks <= 0) {
            return;
        }
        stareTicks--;
        if (mc.player == null || mc.level == null) {
            setStare(-1, 0);
            return;
        }
        Entity target = mc.level.getEntity(stareEntityId);
        if (target == null || !target.isAlive()) {
            // 假人已经散了，惩罚跟着结束
            setStare(-1, 0);
            return;
        }
        lookAtFace(mc, target);
    }

    /** 把本地玩家的 yaw/pitch 直接对准目标的<b>头部</b>。 */
    private static void lookAtFace(Minecraft mc, Entity target) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 face = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        Vec3 delta = face.subtract(eye);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yHeadRot = yaw;
        mc.player.yBodyRot = yaw;
        mc.player.setYHeadRot(yaw);
    }

    /** 退出世界 / 开新局时清干净。 */
    public static void reset() {
        gunDisguise.clear();
        skinSwap.clear();
        setStare(-1, 0);
    }
}
