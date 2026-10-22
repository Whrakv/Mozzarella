package com.mozzarella.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Dedicated shop icon and description. Purchase activation remains in RienLogic. */
public final class RienFuriosoItem extends Item {
    public static final RienFuriosoItem INSTANCE = new RienFuriosoItem();
    private RienFuriosoItem() { super(new Properties().stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述放在 tooltip 最上端，斜体显式关掉；
        // 首行红、其余灰的分色照旧（见 ModTooltips.colored）。
        for (int i = 1; i <= 7; i++)
            lines.add(Component.translatable("item.mozzarella.rien_furioso.tooltip" + i)
                    .withStyle(ModTooltips.colored(i == 1 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        super.appendHoverText(stack, context, lines, flag);
    }
}
