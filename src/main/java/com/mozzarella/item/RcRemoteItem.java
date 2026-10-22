package com.mozzarella.item;

import java.util.Comparator;
import java.util.List;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.RcCarEntity;
import com.mozzarella.rccar.RcCarControlManager;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 【摄影车遥控器】——右键开始遥控自己最近的“镜头”小车（遥控距离可配）。
 * 遥控中的按键（拍照/自爆/退出）不走本物品：客户端把点击都捕获成 {@code RcControlPayload}
 * 的动作位了（见 {@code RcCarClientControl}），所以 use() 只负责"开始"。
 */
public class RcRemoteItem extends Item {

    public RcRemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        if (RcCarControlManager.isControlling(serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }
        double range = Math.max(8, MozzarellaConfig.get().rcCarControlRangeBlocks);
        List<? extends RcCarEntity> cars = serverPlayer.serverLevel().getEntities(
                ModEntities.RC_CAR, car -> car.isOwner(player)
                        && car.distanceToSqr(player) <= range * range);
        RcCarEntity nearest = cars.stream()
                .min(Comparator.comparingDouble(car -> car.distanceToSqr(player)))
                .orElse(null);
        if (nearest == null) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.no_car"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (RcCarControlManager.start(serverPlayer, nearest)) {
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, 1.4f);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.rc_remote.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
