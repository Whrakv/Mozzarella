package com.mozzarella.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 凑so / 亡命凑so 的高级马格南——【消音】【穿墙】【贯穿】【亡命】（Bug 修复 186）
 * 与【爆破】（第 271 项）五种。
 *
 * <p>物品本身<b>没有任何行为</b>，和宿主的普通马格南一样只是一颗躺在包里的子弹；
 * 真正的区别全在开火那一刻按种类分叉（见 {@link SniperAmmo} 与
 * {@code BadSoyokokodaLogic#onShot} / {@code resolveChain}）。</p>
 *
 * <p>装填规则写在提示里：<b>副手拿着哪种就装哪种</b>，副手空着才按物品栏顺序找。
 * 宿主原版只认普通马格南、只扫物品栏，多种弹并存时没法选，所以借副手当选择器。</p>
 */
public class SniperAmmoItem extends Item {

    private final String descKey;

    public SniperAmmoItem(Properties properties, String descKey) {
        super(properties);
        this.descKey = descKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：四种高级马格南的描述原先与 MozzarellaClient 的客户端
        // ItemTooltipCallback 读同一个 <名字>.desc，显示两遍；那条回调已删除。
        // 描述与装填提示都放在 tooltip 最上端，样式统一走 ModTooltips（淡灰、无斜体）。
        ModTooltips.addDesc(tooltip, descKey);
        ModTooltips.addDesc(tooltip, "item.mozzarella.magnum.reload_hint");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
