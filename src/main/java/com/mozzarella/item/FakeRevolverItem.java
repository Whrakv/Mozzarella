package com.mozzarella.item;

import io.wifi.starrailexpress.content.item.RevolverItem;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 【伪装左轮手枪】——外观与 SRE 左轮完全一致，但<b>没有任何功能</b>（不能开枪、不能装填、不会自动丢弃），
 * 只保留手持举枪姿态用于唬人。可丢弃，丢弃后永不消失且任何玩家都无法拾取
 * （见 {@code FakeRevolverDespawnMixin} / {@code FakeRevolverPickupMixin}）。
 *
 * <p>整合自 Koishi 附属模组，效果保持不变；仅改包名与 MOD_ID。</p>
 */
public class FakeRevolverItem extends RevolverItem {

    public static final String NAME = "fake_revolver";

    public FakeRevolverItem() {
        super(new Properties().stacksTo(1));
    }

    /** 无任何交互效果（不能开枪、不能使用），仅保留手持举枪姿态。fail 阻止 SRE 拦截。 */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.fail(player.getItemInHand(hand));
    }

    /** 阻止 SRE 左轮的 inventoryTick 逻辑（如空弹时自动丢弃等）。 */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
    }

    /** 阻止 SRE 左轮使用结束后的丢枪逻辑。 */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
    }

    /** 阻止 SRE 左轮使用完成后的丢枪逻辑。 */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        return stack;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述是 tooltip 最上端的第一批 add，
     * 样式统一走 ModTooltips（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.fake_revolver.desc");
        ModTooltips.addDesc(tooltip, "item.mozzarella.fake_revolver.desc2");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
