package com.mozzarella.item;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.network.OrderMachineEntriesPayload;
import com.mozzarella.role.MeituanOrders;
import com.mozzarella.role.MeituanRole;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 【订单机】——外卖员以外所有玩家开局各拿一个。右键打开订货界面：
 * 自己职业商店的全部金币条目按 {@code meituanDiscountPercent} 打折（半价向下取整），
 * 外加固定的「食物」「饮品」两条托盘取货单。
 *
 * <p>不可用时机：安全时间内（裁定 6）、旁观/已死、外卖员已死（裁定 8：订单机失效）、
 * 自己就是外卖员。</p>
 */
public class OrderMachineItem extends Item {

    public OrderMachineItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }
        if (MeituanRole.isMeituan(sp)) {
            sp.displayClientMessage(Component.translatable("message.mozzarella.meituan.cant_order_self"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!GameUtils.isPlayerAliveAndSurvival(sp)) {
            return InteractionResultHolder.fail(stack);
        }
        if (MeituanOrders.findMeituan(sp.getServer()) == null) {
            sp.displayClientMessage(Component.translatable("message.mozzarella.meituan.machine_dead"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (sp.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)) {
            sp.displayClientMessage(Component.translatable("message.mozzarella.meituan.safe_time_blocked"), true);
            return InteractionResultHolder.fail(stack);
        }
        // 一笔未完成订单期间：默认不能重复下单（可配）
        if (!com.mozzarella.config.MozzarellaConfig.get().meituanAllowRepeatOrders
                && com.mozzarella.role.MeituanOrders.hasActiveOrdersBy(sp.getUUID())) {
            sp.displayClientMessage(Component.translatable("message.mozzarella.meituan.order_pending"), true);
            return InteractionResultHolder.fail(stack);
        }
        // 订单机冷却（完成订单后默认 60 秒）
        int cooldown = com.mozzarella.role.MeituanOrders.cooldownRemainingSeconds(sp);
        if (cooldown > 0) {
            sp.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.machine_cooldown", cooldown), true);
            return InteractionResultHolder.fail(stack);
        }
        pushEntries(sp);
        return InteractionResultHolder.success(stack);
    }

    /** 向该玩家推送最新报价（打开订单机时与职业互换后共用，Bug 修复 3）。 */
    public static void pushEntries(ServerPlayer sp) {
        ServerPlayNetworking.send(sp, new OrderMachineEntriesPayload(buildEntryList(sp)));
    }

    /**
     * Bug 修复 119：报价<b>静默刷新</b>——只更新已打开的订单机 UI，绝不弹窗。
     * 客户端在检测到职业变化且 UI 开着时发 {@code OrderMachineRefreshRequestPayload}，
     * 服务端现算报价后用 {@link com.mozzarella.network.OrderMachineRefreshPayload} 回推。
     */
    public static void pushEntriesSilent(ServerPlayer sp) {
        ServerPlayNetworking.send(sp,
                new com.mozzarella.network.OrderMachineRefreshPayload(buildEntryList(sp)));
    }

    private static List<OrderMachineEntriesPayload.Entry> buildEntryList(ServerPlayer sp) {
        List<OrderMachineEntriesPayload.Entry> entries = new ArrayList<>();
        for (MeituanOrders.Offer offer : MeituanOrders.buildOffers(sp)) {
            entries.add(new OrderMachineEntriesPayload.Entry((byte) offer.kind().ordinal(),
                    offer.icon(), offer.price()));
        }
        return entries;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.order_machine.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
