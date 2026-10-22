package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bug 172（亡命凑so【隐匿行踪】重做）的<b>客户端账本</b>：当前哪些玩家正处在
 * "不被直觉透视"状态、各自免疫到哪一刻结束。
 *
 * <p>直觉高亮由<b>观察者自己的客户端</b>计算（宿主 {@code InstinctManager}），服务端没法
 * 替别人关掉这份渲染，只能把状态广播过来（{@code InstinctImmunityPayload}）——所有客户端
 * 都把"谁免疫到几刻"记在这里；直觉通用事件 {@code ALIVE_COMMON_BEFORE_EVENT} 在渲染每个
 * 目标前先查它：目标免疫 → 返回 FALSE（宿主整条着色管线短路，不画任何轮廓）。</p>
 *
 * <p>与 {@link JudasShadowClientState} 同理放在主源集：客户端 mixin / 事件回调都要引用，
 * 而主源集是两边共用的编译单元。到期条目在 {@link #isImmune} 读时惰性清理，跨局残留由
 * 客户端 {@code OnGameEnd} / 对局启动检测兜底清空。</p>
 */
public final class InstinctImmunityClientState {

    /** 玩家 UUID → 免疫结束的（客户端）游戏刻。 */
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private InstinctImmunityClientState() {
    }

    /**
     * 记入 / 撤销一份免疫。
     *
     * @param remainingTicks    剩余刻数；≤ 0 = 撤销（射击等行为使其提前失效）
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

    /** 此刻（{@code gameTime}）该玩家是否正被免疫。顺带惰性清理已过期的条目。 */
    public static boolean isImmune(UUID player, long gameTime) {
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
