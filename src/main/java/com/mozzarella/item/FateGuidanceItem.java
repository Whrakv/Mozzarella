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
 * 命运少女的核心道具【命运的指引】（1.13.2 第二批改造）。
 *
 * <h3>旧行为 → 新行为</h3>
 * <p>旧版本是"对准一名杀手长按 {@code haiqingSwapHoldSeconds} 秒直接互换"（走
 * {@code ChargeableItem} 蓄力条 + 正前方 4 格判定）。现在改成<b>两段式邀请</b>：</p>
 * <ol>
 *   <li>手持本道具<b>右键</b> → 弹出选择窗口 → 挑一名杀手同伙（杀手阵营 + 杀手方中立）→ 确认；</li>
 *   <li>对方收到【命运的指引？】与弹窗提示，他<b>右键那张邀请函</b>才真正互换
 *       （身份 / 物品 / 金币，<b>无视距离</b>），并让她获得 60 金币、【宿命回响】次数 +1。</li>
 * </ol>
 * <p>流程与校验都在 {@link HaiqingInvite}：右键只负责"开窗 + 本地告知"，
 * 真正的发邀请与互换全在服务端。</p>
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
