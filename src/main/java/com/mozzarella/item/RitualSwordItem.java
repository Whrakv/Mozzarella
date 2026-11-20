package com.mozzarella.item;

import io.wifi.starrailexpress.content.item.BatItem;
import net.minecraft.world.item.Item;

/**
 * 2.8.21：「仪礼剑」。投稿口径"与球棒相同"——直接继承宿主的 {@link BatItem}，
 * 手感、伤害与球棒一致，只换名字与模型。
 */
public class RitualSwordItem extends BatItem {

    public RitualSwordItem(Item.Properties properties) {
        super(properties);
    }
}
