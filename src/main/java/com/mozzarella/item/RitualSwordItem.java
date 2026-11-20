package com.mozzarella.item;

import io.wifi.starrailexpress.content.item.BatItem;
import io.wifi.starrailexpress.content.item.api.SREItemProperties;
import io.wifi.starrailexpress.util.AdventureUsable;
import net.minecraft.world.item.Item;

/**
 * 2.8.21：「仪礼剑」。
 *
 * <p>2.8.30：<b>不再继承撬棍</b>。撬棍没有 `TrainWeapon` 标记，左键打不死人；
 * 而开门这件事只要求实现 `DoorCustomOpenItem` 标记（`SmallDoorBlock` 里就是
 * `instanceof DoorCustomOpenItem`）。所以这里继承 {@link BatItem}（保留球棒的击杀手感），
 * 再补两个标记接口：能开门、冒险模式可用，并且**不进入任何冷却**。</p>
 */
public class RitualSwordItem extends BatItem
        implements SREItemProperties.DoorCustomOpenItem, AdventureUsable {

    public RitualSwordItem(Item.Properties properties) {
        super(properties);
    }
}
