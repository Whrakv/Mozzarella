package com.mozzarella.item;

import com.mozzarella.role.HiroIntel;
import com.mozzarella.role.NikaidoHiroLogic;

import java.util.List;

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
 * 【希罗的手机】（二阶堂希罗，B4）：右键查看「上周目」的情报。
 *
 * <p>本体是我们自己注册的物品，模型指向宿主的电话机贴图
 * （{@code assets/mozzarella/models/item/hiro_phone.json} → {@code noellesroles:item/telephone}），
 * 这样既不用画新图，也不会把宿主那件电话机自带的一行 tooltip 带进来。</p>
 *
 * <p>真正的内容由服务端发 {@code HiroPhonePayload}（{@link NikaidoHiroLogic#sendPhone}），
 * 客户端收到后开 {@code HiroPhoneScreen}——情报本身是跨局数据，客户端不可能自己算。</p>
 */
public class HiroPhoneItem extends Item {

    public HiroPhoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (!HiroIntel.isHiro(serverPlayer)) {
                // 第 143 项（用户 9/30）：非希罗拿到手机时给一条提示——此前是静默 pass，
                // 玩家只会以为"这东西坏了"。
                serverPlayer.displayClientMessage(
                        net.minecraft.network.chat.Component
                                .translatable("message.mozzarella.nikaido_hiro.phone_locked")
                                .withStyle(net.minecraft.ChatFormatting.GRAY),
                        true);
                return InteractionResultHolder.pass(stack);
            }
            NikaidoHiroLogic.sendPhone(serverPlayer);
        }
        return InteractionResultHolder.success(stack);
    }

    /**
     * 第 229 项（用户 10/1）：本物品原先没有任何描述，
     * 现补上——描述放在 tooltip 最上端、样式统一走 ModTooltips（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.hiro_phone.desc");
        // 2.4.4：它进了宿主的"他人不可见"表，这里补上那一行说明（与防御药剂等宿主物品一致）
        ModTooltips.addInvisibleTip(tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
