package com.mozzarella.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 第 229 项（用户 10/1）：带描述的普通物品。
 *
 * <p>{@code ModItems} 里有一批物品本身<b>没有任何行为</b>（图标物品、扫帚、接单机……），
 * 以前不给它们写子类，描述全靠 {@code MozzarellaClient} 那条扫命名空间的客户端回调补上；
 * 那条回调与各物品自己的 {@code appendHoverText} 是同一个 lang 键的两条来路，会造成描述重复，
 * 已按本项要求删除。这些物品于是需要一个"只是多一段描述"的最小外壳。</p>
 *
 * <p>描述放在 {@code appendHoverText} 的<b>第一个</b>位置（先于 super），
 * 位置与样式统一交给 {@link ModTooltips}。</p>
 */
public class DescItem extends Item {

    /** 要显示的描述键，按传入顺序依次追加（多行文本写在值里用 {@code \n} 分隔）。 */
    private final String[] descKeys;

    public DescItem(Properties properties, String... descKeys) {
        super(properties);
        this.descKeys = descKeys;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (String key : descKeys) {
            ModTooltips.addDesc(tooltip, key);
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
