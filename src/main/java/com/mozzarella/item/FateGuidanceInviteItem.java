package com.mozzarella.item;

import com.mozzarella.role.HaiqingInvite;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 【命运的指引？】——命运少女通过【命运的指引】发给杀手同伙的<b>互换邀请函</b>（1.13.2 第二批）。
 *
 * <p>持有者（被她选中的那名杀手同伙）<b>右键</b>即接受邀请：与邀请者互换身份、物品、金币
 * （<b>无视距离</b>），邀请者获得 {@code haiqingGuidanceSwapReward}（默认 60）金币，
 * 【宿命回响】次数 +1。流程与校验见 {@link HaiqingInvite#accept}。</p>
 *
 * <p>与【命运的指引】一样：<b>手持时其他玩家看不见</b>（宿主 {@code TMMItems.INVISIBLE_ITEMS}
 * 列表，见 {@code ModItems.init()}），自己第一人称照常可见。</p>
 */
public class FateGuidanceInviteItem extends Item {

    public FateGuidanceInviteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }
        boolean handled = HaiqingInvite.accept(sp);
        if (handled) {
            stack.shrink(1);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        // 第 229 项（用户 10/1）：同【命运的指引】——描述只留这一份、放在 tooltip 最上端，
        // 样式统一走 ModTooltips（淡灰、无斜体）。
        ModTooltips.addDesc(tooltip, "item.mozzarella.fate_guidance_invite.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
