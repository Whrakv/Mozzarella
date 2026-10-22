package com.mozzarella.role;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 第 134 项（凑so【隐匿行踪·代偿】）的<b>客户端账本</b>：谁是"代偿已就绪"的状态。
 *
 * <p>技能名换键由客户端 mixin 在 {@code RoleSkill$Definition#nameKey} 的 RETURN 上做，
 * 只影响本地玩家自己的技能栏；服务端在状态<b>变化</b>时单发本人
 * （{@link com.mozzarella.network.SoyokokodaCompensationPayload}），所以这份账本
 * 几乎只会有本地玩家一条记录。按 UUID 记账与
 * {@link LooseHasteWindowClientState} / {@link InstinctImmunityClientState} 一致，
 * 跨局残留由对局开始 / 断线的清理兜底（{@link #clear}）。</p>
 */
public final class SoyokokodaCompensationClientState {

    private static final Set<UUID> ARMED = Collections.synchronizedSet(new HashSet<>());

    private SoyokokodaCompensationClientState() {
    }

    public static void set(UUID player, boolean armed) {
        if (player == null) {
            return;
        }
        if (armed) {
            ARMED.add(player);
        } else {
            ARMED.remove(player);
        }
    }

    public static boolean isArmed(UUID player) {
        return player != null && ARMED.contains(player);
    }

    public static void clear() {
        ARMED.clear();
    }
}
