package com.mozzarella.client;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.network.HaiqingTraumaSyncPayload;

/**
 * 客户端【命运创伤】快照：服务端全服广播创伤者列表，杀手的直觉高亮读这里。
 * 对局开始 / 结束由服务端推空列表，配合跨局清理钩子双保险（对照犹大标记轮廓的教训）。
 *
 * <p>1.13.2 起这份快照多了两个面孔：{@code notified}（已过提示延迟的创伤者，顶部常驻横幅只认它）
 * 与 {@code active}（创伤是否激活 = 理智正被锁死）。两者都由服务端现算现推，
 * 客户端<b>不自己数 tick</b>——中途加入、掉线重连的客户端数不出别人拿到创伤多久了。</p>
 */
public final class HaiqingTraumaClientState {

    private static final Set<UUID> TRAUMATIZED = new HashSet<>();

    /** 已过提示延迟的创伤者（{@link #TRAUMATIZED} 的子集）。 */
    private static final Set<UUID> NOTIFIED = new HashSet<>();

    /** 创伤是否激活（场上没有命运少女以外的杀手 → 创伤者理智被锁定）。 */
    private static boolean active;

    private HaiqingTraumaClientState() {
    }

    public static void accept(HaiqingTraumaSyncPayload payload) {
        TRAUMATIZED.clear();
        TRAUMATIZED.addAll(payload.traumatized());
        NOTIFIED.clear();
        NOTIFIED.addAll(payload.notified());
        active = payload.active();
    }

    public static boolean isTraumatized(UUID uuid) {
        return TRAUMATIZED.contains(uuid);
    }

    /**
     * 该玩家是否已经过了提示延迟（顶部常驻横幅认这个，<b>不</b>认 {@link #isTraumatized}）。
     * 刚拿到创伤的那十几秒里屏幕上故意什么都不显示——那正是他还不知道周围人听不见自己的时候。
     */
    public static boolean isNotified(UUID uuid) {
        return NOTIFIED.contains(uuid);
    }

    /** 创伤是否激活（理智锁定中）。顶部横幅用它来分颜色。 */
    public static boolean isActive() {
        return active;
    }

    public static void clear() {
        TRAUMATIZED.clear();
        NOTIFIED.clear();
        active = false;
    }
}
