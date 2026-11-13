package com.mozzarella.item;

import java.util.List;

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

/**
 * 命运少女的核心道具【命运的指引】。
 *
 * <h3>2.4.0：从"选 1 名杀手同伙"改为"选 2 名存活玩家互换身份"</h3>
 * <ol>
 *   <li>手持本道具<b>右键</b> → 弹出玩家选择窗口 → <b>勾选 2 名存活玩家</b> → 确认；</li>
 *   <li>若选中的两人是<b>命运少女本人 + 一名杀手阵营/杀手中立阵营的队友</b>：沿用旧版邀请流程——
 *       队友收到【命运的指引？】，他<b>右键那张邀请函</b>才真正互换；</li>
 *   <li>其余组合：按阵营互斥矩阵（{@code HaiqingFactions}）判定，合法就<b>立刻</b>互换这两个人的身份，
 *       不合法则给发起者一条固定文案的提示、什么也不消耗。</li>
 * </ol>
 * <p>流程与校验都在 {@link HaiqingInvite}：右键只负责"开窗 + 本地告知"，
 * 真正的判定与互换全在服务端（互换本体复用 {@code HaiqingSwap#perform}）。</p>
 *
 * <p>本道具<b>不再于商店出售</b>，只能靠【你有我有】累计转账或【宿命回响】者死亡时补发。</p>
 */
public class FateGuidanceItem extends Item {

    public FateGuidanceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }
        HaiqingInvite.openSelect(sp);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述只留这一份、且必须是 tooltip 的第一行。
        // 之前 item.mozzarella.fate_guidance.desc 同时被这里和 MozzarellaClient 的
        // 客户端 ItemTooltipCallback 读走，同一段文字显示了两遍；那条回调已删除，
        // 位置与样式统一走 ModTooltips（淡灰、无斜体）。
        ModTooltips.addDesc(tooltip, "item.mozzarella.fate_guidance.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
