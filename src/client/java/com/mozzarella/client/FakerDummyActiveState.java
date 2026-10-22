package com.mozzarella.client;

/**
 * 场上是否还存在着<b>属于本地伪造家自己</b>的假人（Bug 修复 143）。
 *
 * <p>假人在场期间【伪造】的 {@code requestSpawn} 被服务端拦死（Bug 修复 120），
 * 技能不可用，技能名应显示「暂无法使用」。假人主人（{@code FakerDummyEntity.ownerUuid}）
 * 不进 entityData、客户端数不了这个条件，所以由服务端的 {@code FakerDummyActivePayload}
 * 在假人成功生成后置 {@code true}、在假人消失的每一处收尾（自然消散 / 挨打消散 /
 * 主人死亡 / 结算清理）置 {@code false}。</p>
 *
 * <p>放在 {@code com.mozzarella.client} 而不是 mixin 包——mixins.json 声明的包禁止被普通类引用。</p>
 */
public final class FakerDummyActiveState {

    private static boolean ownDummyActive = false;

    private FakerDummyActiveState() {
    }

    // ==================== 收包入口 ====================

    public static void setOwnDummyActive(boolean active) {
        ownDummyActive = active;
    }

    public static void reset() {
        ownDummyActive = false;
    }

    // ==================== 查询 ====================

    /** 本地伪造家自己的假人是否还在场上（技能名应显示「暂无法使用」）。 */
    public static boolean isOwnDummyActive() {
        return ownDummyActive;
    }
}
