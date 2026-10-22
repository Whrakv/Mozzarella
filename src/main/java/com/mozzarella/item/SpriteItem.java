package com.mozzarella.item;

import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.component.FoodDrinkGlowComponent;

/**
 * 【雪碧】——可饮用的饮品，喝完可完成 SRE 的"喝点东西"任务
 * （{@link SREPlayerTaskComponent#drinkCocktail()}）。运动员改造的"雪人四项"之一。
 *
 * <p>整合自 Koishi 附属模组，效果保持不变。</p>
 */
public class SpriteItem extends PotionItem {

    public SpriteItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (user instanceof Player player) {
            FoodDrinkGlowComponent.playerDrink(player, stack);
            SREPlayerTaskComponent.KEY.get(player).drinkCocktail(); // 完成"喝点东西"任务
        }
        ItemStack result = super.finishUsingItem(stack, world, user);
        if (user instanceof Player player && !player.getAbilities().instabuild) {
            result.shrink(result.getCount());
        }
        return result;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端（先于 super 的药水效果行），
     * 样式统一走 ModTooltips（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.sprite.desc1");
        ModTooltips.addDesc(tooltip, "item.mozzarella.sprite.desc2");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
