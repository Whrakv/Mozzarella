package com.mozzarella.item;

import com.mozzarella.block.ModBlocks;
import com.mozzarella.role.ElevatorLogic;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/**
 * 电梯绑定工具（1.13 计划第九节）。
 *
 * <ul>
 *   <li><b>右键电梯间</b>：未在绑定模式 → 进入绑定模式（该间成为组首成员）；
 *       绑定模式下右键电梯间 → 加入组（去重），每加一个成员即写入全部成员的方块实体。</li>
 *   <li><b>左键（攻击任意方块）</b>：完成绑定并退出绑定模式（拦截破坏，见
 *       {@link ElevatorLogic#register} 的 {@code AttackBlockCallback}）。</li>
 * </ul>
 *
 * <p>同一电梯组的电梯间按高度排序确定上下层（传送逻辑见 {@link ElevatorLogic#serverTick}）。</p>
 */
public class ElevatorBindingItem extends Item {

    public ElevatorBindingItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }
        if (context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.ELEVATOR)) {
            ElevatorLogic.onBindUse(player, context.getClickedPos());
        } else {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.elevator.wrong_target"), true);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.elevator_binding_tool.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
