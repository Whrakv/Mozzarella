package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bug 修复 187（亡命凑so【隐匿行踪·急行】）的<b>客户端账本</b>：本地玩家（及其它
 * 收到过窗口包的玩家）正处于"射击后急行窗口"的到期时刻。
 *
 * <p>窗口只影响<b>本人技能栏的名字</b>（技能名换键由客户端 mixin 在
 * {@code RoleSkill$Definition#nameKey} RETURN 上换，只对本地玩家生效），服务端单发本人
 * （{@code LooseHasteWindowPayload}）；所以这份账本几乎只会有本地玩家一条记录。
 * 按 UUID 记账是与 {@link InstinctImmunityClientState} 一致的做法，为将来可能的
 * 他人可见效果预留。到期条目在 {@link #isInWindow} 读时惰性清理，跨局残留由客户端
 * {@code OnGameEnd} / 对局启动检测兜底清空（{@link #clear}）。</p>
 */
public final class LooseHasteWindowClientState {

    /** 玩家 UUID → 窗口结束的（客户端）游戏刻。 */
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private LooseHasteWindowClientState() {
    }

    /**
     * 记入 / 撤销一份窗口。
     *
     * @param remainingTicks    剩余刻数；≤ 0 = 撤销
     * @param receivedGameTime  收到包那一刻的 {@code level.getGameTime()}（折算绝对到期用）
     */
    public static void set(UUID player, int remainingTicks, long receivedGameTime) {
        if (player == null) {
            return;
        }
        if (remainingTicks <= 0) {
            UNTIL.remove(player);
        } else {
            UNTIL.put(player, receivedGameTime + remainingTicks);
        }
    }

    /** 此刻（{@code gameTime}）该玩家是否正处急行窗口。顺带惰性清理已过期的条目。 */
    public static boolean isInWindow(UUID player, long gameTime) {
        if (player == null) {
            return false;
        }
        Long until = UNTIL.get(player);
        if (until == null) {
            return false;
        }
        if (until <= gameTime) {
            UNTIL.remove(player);
            return false;
        }
        return true;
    }

    public static void clear() {
        UNTIL.clear();
    }
}
