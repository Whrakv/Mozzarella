package com.mozzarella.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;

/**
 * 【魔法·互换】的客户端锁定标记（Bug 修复 143 + 1.13.0.6 永久锁定）。
 *
 * <p>两种锁：</p>
 * <ul>
 *   <li><b>窗口锁（发起方）</b>：互换进行中、且本地玩家正是<b>发起方（原米莉亚）</b>时，
 *       技能名改显「暂无法使用」——只有被互换的那位（此刻是"新的米莉亚"）按技能键才能
 *       提前收场。客户端自己判不了这个条件（换职/换皮对双方是对称的），所以由服务端的
 *       {@code SaekiMiriaLockPayload} 在互换成立时置 {@code active = true}、在每一次收尾
 *       （自然换回 / 提前结束 / 死亡定格）置 {@code false}。</li>
 *   <li><b>永久锁定</b>（1.13.0.6）：新米莉亚蹲下 + 技能键主动锁定后，双方身份定格、
 *       技能永久失效——技能名应改显「——」。由同一包的 {@code permanent = true} 标记，
 *       双方各自收到同一份，客户端拿 {@code miria}/{@code partner} 与自己比对。</li>
 * </ul>
 *
 * <p>放在 {@code com.mozzarella.client} 而不是 mixin 包——mixins.json 声明的包禁止被普通类引用。</p>
 */
public final class SaekiMiriaLockState {

    /** 互换发起方（原米莉亚）的 UUID；没有进行中的互换时为 null。 */
    private static UUID initiator;

    /** 本地是否正处于一次互换中（窗口锁）。 */
    private static boolean active;

    /** 永久锁定的当事人（发起方）；未永久锁定时为 null。 */
    private static UUID permA;

    /** 永久锁定的当事人（被换方）；未永久锁定时为 null。 */
    private static UUID permB;

    private SaekiMiriaLockState() {
    }

    // ==================== 收包入口 ====================

    /** 收 {@code SaekiMiriaLockPayload}：{@code active = false} 时一并清掉发起方。 */
    public static void update(UUID miriaUuid, UUID partnerUuid, boolean windowLocked,
            boolean permanent) {
        initiator = windowLocked ? miriaUuid : null;
        active = windowLocked;
        if (permanent) {
            permA = miriaUuid;
            permB = partnerUuid;
        } else {
            permA = null;
            permB = null;
        }
    }

    public static void reset() {
        initiator = null;
        active = false;
        permA = null;
        permB = null;
    }

    // ==================== 查询 ====================

    /** 本地玩家是否正是互换发起方、且互换仍在进行中（技能名应显示「暂无法使用」/「——」）。 */
    public static boolean isLocalInitiatorLocked() {
        if (!active || initiator == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return false;
        }
        return initiator.equals(mc.player.getUUID());
    }

    /** 本地玩家是否已卷入<b>永久锁定</b>（1.13.0.6：技能名应改显「——」）。 */
    public static boolean isLocalPermanentLocked() {
        if (permA == null || permB == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return false;
        }
        UUID self = mc.player.getUUID();
        return permA.equals(self) || permB.equals(self);
    }
}
