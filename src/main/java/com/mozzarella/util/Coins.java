package com.mozzarella.util;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.minecraft.world.entity.player.Player;

/**
 * 局内金币的小工具。
 *
 * <p>宿主的 {@code SREPlayerShopComponent.addToBalance} <b>没有下限保护</b>——扣的比余额多就
 * 直接把余额扣成负数。负数余额会带来一连串连锁反应：金币 HUD 与商店显示错乱、
 * 所有"余额不足"的判断从此常年成立（转账/扣款/购买全部失效）。
 * 命运少女与外卖员都要"把宿主先发的任务奖励扣回"，一旦余额本来就不够扣，就会踩到这一条。</p>
 *
 * <p>所以凡是要扣钱的地方，都应当先经过 {@link #deductUpTo}，把金额夹到当前余额之内。</p>
 */
public final class Coins {

    private Coins() {
    }

    /**
     * 从玩家余额里扣钱，<b>最多扣到 0</b>，绝不扣成负数。
     *
     * @param player 玩家
     * @param amount 想扣的金额（&lt;= 0 时不动作）
     * @return 实际扣掉的金额（0 = 余额本来就已为 0，什么都没扣）
     */
    public static int deductUpTo(Player player, int amount) {
        if (player == null || amount <= 0) {
            return 0;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        if (shop == null) {
            return 0;
        }
        int actual = Math.min(amount, Math.max(0, shop.balance));
        if (actual > 0) {
            shop.addToBalance(-actual);
        }
        return actual;
    }
}
