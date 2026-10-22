package com.mozzarella.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 【巧乐兹】——可食用的雪糕，吃完可完成 SRE 的"吃点东西"任务（食物属性由宿主 FoodItem 逻辑处理）。
 * 运动员改造的"雪人四项"之一。
 *
 * <p>整合自 Koishi 附属模组，效果保持不变。</p>
 */
public class QiaoleziItem extends Item {

    public QiaoleziItem(Properties properties) {
        super(properties);
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.qiaolezi.desc1");
        ModTooltips.addDesc(tooltip, "item.mozzarella.qiaolezi.desc2");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
