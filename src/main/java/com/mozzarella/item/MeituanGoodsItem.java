package com.mozzarella.item;

import com.mozzarella.role.MeituanRole;

import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * 【货物箱】（Bug 修复 93/94/98/96/19）——外卖员配送的实体货物，与具体订单一一绑定。
 *
 * <p>货物内容与订单号写在 {@code CUSTOM_DATA}（{@code orderId} + {@code goods} 内联 NBT），
 * 不再是"长得一样的箱子数几个"：</p>
 * <ul>
 *   <li>商店货下单、托盘取货（Bug 98）都会生成<b>带订单号</b>的货箱；</li>
 *   <li>外卖员只能<b>手持货箱</b>右键对应顾客交付（Bug 94），交付错目标有提示；</li>
 *   <li>其他玩家拿到货箱后：右键玩家 = 把箱内物品给予目标，右键空气 = 自己拆开（Bug 93）；</li>
 *   <li>订单作废时按订单号清掉对应货箱（Bug 96）；货箱不在外卖员手里 = 被偷，作废对应订单（Bug 93/19）。</li>
 * </ul>
 */
public class MeituanGoodsItem extends Item {

    public MeituanGoodsItem(Properties properties) {
        super(properties);
    }

    /** 读货箱绑定的订单号；不是货箱 / 无绑定返回 -1。 */
    public static int orderIdOf(ItemStack stack) {
        if (stack == null || !stack.is(ModItems.MEITUAN_GOODS)) {
            return -1;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("orderId") ? tag.getInt("orderId") : -1;
    }

    /** 读货箱内的货物（复制品）；无货物返回空栈。 */
    public static ItemStack goodsOf(ItemStack stack, HolderLookup.Provider registry) {
        if (stack == null || !stack.is(ModItems.MEITUAN_GOODS)) {
            return ItemStack.EMPTY;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains("goods")) {
            return ItemStack.EMPTY;
        }
        ItemStack goods = ItemStack.parseOptional(registry, tag.getCompound("goods"));
        return goods == null ? ItemStack.EMPTY : goods;
    }

    /**
     * 右键空气 / 方块：拆开货箱。
     * <ul>
     *   <li><b>外卖员</b>：职业操守——货物只能亲手交给顾客，自己拆开不行（Bug 94）；</li>
     *   <li><b>其他玩家</b>：把箱内货物放进自己背包，货箱消失（Bug 93）。</li>
     * </ul>
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }
        if (MeituanRole.isMeituan(sp)) {
            // Bug 修复 181：与"交付错顾客"统一成同一句提示
            sp.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.goods_right_customer"), true);
            return InteractionResultHolder.consume(stack);
        }
        ItemStack goods = goodsOf(stack, sp.registryAccess());
        if (goods.isEmpty()) {
            sp.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.empty_goods"), true);
            return InteractionResultHolder.consume(stack);
        }
        if (!sp.getInventory().add(goods.copy())) {
            sp.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.my_inventory_full"), true);
            return InteractionResultHolder.consume(stack);
        }
        stack.shrink(1);
        sp.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.opened_goods", goods.getHoverName()), true);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.meituan_goods.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
