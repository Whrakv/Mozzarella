package com.mozzarella.item;

import com.mozzarella.role.PigBoAttack;
import io.wifi.starrailexpress.content.item.KnifeItem;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import com.mozzarella.config.MozzarellaConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** 复用宿主刀的蓄力、姿势和命中包，射程由波奇配置覆盖；服务端命中由 PigBoKnifeMixin 接管。 */
public final class EarthWhipItem extends KnifeItem {
    public static final int DEFAULT_DURABILITY = 3;

    /** 商店发货按当前配置写入耐久；0 表示无限使用。 */
    public static ItemStack freshStack() {
        ItemStack stack = new ItemStack(ModItems.EARTH_WHIP);
        int uses = Math.max(0, MozzarellaConfig.get().pigBoWhipDurability);
        if (uses == 0) {
            stack.remove(DataComponents.MAX_DAMAGE);
            stack.remove(DataComponents.DAMAGE);
        } else {
            stack.set(DataComponents.MAX_DAMAGE, uses);
            stack.set(DataComponents.DAMAGE, 0);
        }
        return stack;
    }

    /** 其他职业从掉落/物品发放拿到默认鞭子时，首次使用按配置写入耐久。 */
    public static void prepareDurability(ItemStack stack) {
        if (stack.getDamageValue() != 0 || stack.getMaxDamage() != DEFAULT_DURABILITY) return;
        int uses = Math.max(0, MozzarellaConfig.get().pigBoWhipDurability);
        if (uses == DEFAULT_DURABILITY) return;
        if (uses == 0) {
            stack.remove(DataComponents.MAX_DAMAGE);
            stack.remove(DataComponents.DAMAGE);
        } else {
            stack.set(DataComponents.MAX_DAMAGE, uses);
            stack.set(DataComponents.DAMAGE, 0);
        }
    }

    public EarthWhipItem(Properties properties) {
        super(properties);
    }

    /** 耐久已经用光、但还没按右键用坏。这一状态下右键不再蓄力，左键处决照旧。 */
    public static boolean isExhausted(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    /**
     * 消耗一点耐久；最后一点只把耐久压满，<b>不</b>销毁物品。
     *
     * <p>原版 {@code hurtAndBreak} 在耐久归零那一刻就直接把物品移除，那样"耐久耗尽"这个状态根本
     * 存在不了。这里改成：用满之后鞭子留在手上（{@link #isExhausted} 为真、右键失去蓄力、左键
     * 仍能处决「那个」），之后再用一次右键才走原版销毁。配置 0（无限使用）没有耐久组件，直接跳过。</p>
     */
    public static void consumeUse(ItemStack stack, Player holder) {
        if (!stack.isDamageableItem()) return;
        int max = stack.getMaxDamage();
        if (stack.getDamageValue() + 1 >= max) {
            stack.setDamageValue(max);
            return;
        }
        stack.hurtAndBreak(1, holder, EquipmentSlot.MAINHAND);
    }

    /**
     * 耐久用尽后右键即用坏：走原版销毁流程（破坏音效 + 移除物品）。
     *
     * <p>客户端 {@code KnifeItem#use} 本来会因 {@code damageValue >= maxDamage} 直接 fail，只要
     * 服务端跑到这里就够了——原版客户端无论 {@code use} 返回什么都会把
     * {@code ServerboundUseItemPacket} 发出去，所以这里只在服务端动手。</p>
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (!isExhausted(stack)) {
            return super.use(world, user, hand);
        }
        if (!world.isClientSide) {
            stack.hurtAndBreak(1, user, EquipmentSlot.MAINHAND);
        }
        return InteractionResultHolder.consume(stack);
    }

    /** 耐久用尽的鞭子不能再蓄力（服务端兜底；客户端已在上面的 {@link #use} 里拦下）。 */
    @Override
    public boolean canStartKnifeCharge(Level world, Player user, InteractionHand hand, ItemStack stack) {
        return !isExhausted(stack) && super.canStartKnifeCharge(world, user, hand, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述挪到 tooltip 最上端（先于 super，也就先于宿主刀那套提示），
        // 样式统一走 ModTooltips（淡灰、无斜体）。
        ModTooltips.addDesc(tooltip, "item.mozzarella.earth_whip.desc.right");
        ModTooltips.addDesc(tooltip, "item.mozzarella.earth_whip.desc.left");
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public boolean onKnifeChargeReleased(ItemStack stack, Level level, Player player, int chargedTicks) {
        if (!level.isClientSide && chargedTicks >= getMinKnifeChargeTicks(stack, player)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), PigBoAttack.WHIP_CRACK,
                    SoundSource.PLAYERS, 1f, 1f);
        }
        return false;
    }
}
