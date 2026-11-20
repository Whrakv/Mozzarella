package com.mozzarella.item;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.hiro.HiroAscension;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 2.8.21：「超凡升天」（投稿原名"上吊绳"）。
 *
 * <p>在有天花板的位置下方手持<b>长按右键 5 秒</b>触发「死亡回溯时刻」。
 * 长按期间不可移动、不可跳跃（移动锁在 {@link HiroAscension} 的每刻任务里续），
 * 移动/受击/掉落不会中断。触发后本物品消失。</p>
 */
public class AscensionRopeItem extends Item {

    public AscensionRopeItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return Math.max(1, MozzarellaConfig.get().hiroAscensionChannelSeconds) * 20;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.startUsingItem(hand);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                HiroAscension.beginChannel(sp);
            }
        }
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
            HiroAscension.onChannelFinished(sp);
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
