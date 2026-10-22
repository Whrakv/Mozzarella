package com.mozzarella.item;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.GrappleHookEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 钩锁：右键沿视线抛出一个钩子，命中墙/玩家后把使用者拉过去，见 {@link GrappleHookEntity}。
 * 三四（小骑士）开局携带。整合自 Whrakv's Extra Roles，效果不变。
 */
public class GrappleHookItem extends Item {

    public GrappleHookItem(Properties properties) {
        super(properties);
    }

    /** 冷却（tick）走配置，即时生效。见 {@link MozzarellaConfig#sansiGrappleCooldownSeconds}。 */
    private static int cooldownTicks() {
        return Math.max(0, MozzarellaConfig.get().sansiGrappleCooldownSeconds) * 20;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        // 安全时间禁用
        if (player.hasEffect(ModEffects.SAFE_TIME)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.sansi.grapple_safe_time")
                                .withStyle(ChatFormatting.GRAY),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide()) {
            GrappleHookEntity.shootFrom(player);
        }
        player.getCooldowns().addCooldown(this, cooldownTicks());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.grapple_hook.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
