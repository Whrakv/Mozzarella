package com.mozzarella.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 【长子名分】——堕化犹大的强化道具，纯被动，持有即生效，不需要使用。
 *
 * <p>持有时改变【暗仪刺刀】的表现：遁影期间接触判定范围变大（影子本身大小不变）、
 * 标记致死门槛从 3 层降到 2 层、蓄力结束时在原地释放黑烟。具体作用见
 * {@code JudasShadow}——效果全部由刺刀那边查询本物品是否在背包里来决定。</p>
 */
public class BirthrightItem extends Item {

    public BirthrightItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述只留这一份、放在 tooltip 最上端，样式统一走 ModTooltips
        //（淡灰、无斜体）。原先这里是 DARK_GRAY 且与客户端 ItemTooltipCallback 读同一个
        // item.mozzarella.birthright.desc，导致同一条描述显示两遍——那条回调已删除。
        ModTooltips.addDesc(tooltip, "item.mozzarella.birthright.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
