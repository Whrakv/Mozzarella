package com.mozzarella.item;

import io.wifi.starrailexpress.content.item.BatItem;
import net.minecraft.world.item.Item;

/**
 * 2.8.21：「仪礼剑」。
 *
 * <p>2.8.31：回归纯球棒（`BatItem`）。之前的 `DoorCustomOpenItem` 标记方案实测不能开门，
 * 撬门改由 {@code HiroAscension} 在魔女化时直接发宿主自己的「撬棍」与「撬锁器」。</p>
 */
public class RitualSwordItem extends BatItem {

    public RitualSwordItem(Item.Properties properties) {
        super(properties);
    }
}
