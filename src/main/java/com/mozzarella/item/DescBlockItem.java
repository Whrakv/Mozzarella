package com.mozzarella.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * 第 229 项（用户 10/1）：带描述的方块物品（电梯间 / 禁止镶板）。
 *
 * <p>与 {@link DescItem} 同一套口径——描述是 {@code appendHoverText} 的第一批 add，
 * 样式由 {@link ModTooltips} 统一给（淡灰、无斜体）。之所以单独一个类：
 * 方块物品必须是 {@link BlockItem} 的子类，跟 {@code DescItem} 没法共用。</p>
 */
public class DescBlockItem extends BlockItem {

    /** 要显示的描述键，按传入顺序依次追加。 */
    private final String[] descKeys;

    public DescBlockItem(Block block, Properties properties, String... descKeys) {
        super(block, properties);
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
