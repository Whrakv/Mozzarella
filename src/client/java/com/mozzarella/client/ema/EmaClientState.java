package com.mozzarella.client.ema;

/**
 * 客户端侧的樱羽艾玛状态（由 {@code EmaStatePayload} 写入）。
 *
 * <p>{@link #active()} = 服务端认为她"已经知晓自己的身份"。false 时：
 * 职业名显示成「平民」（{@code EmaDisguiseMixin}）、技能栏不显示技能（{@code EmaSkillHideMixin}）。</p>
 */
public final class EmaClientState {

    private static boolean active;
    private static int stage;
    private static boolean stage3Used;

    private EmaClientState() {
    }

    public static void update(boolean isActive, int newStage, boolean used) {
        active = isActive;
        stage = newStage;
        stage3Used = used;
    }

    public static boolean active() {
        return active;
    }

    public static int stage() {
        return stage;
    }

    public static boolean stage3Used() {
        return stage3Used;
    }

    public static void clear() {
        active = false;
        stage = 0;
        stage3Used = false;
    }
}
