package com.mozzarella.item;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.MotorcycleEntity;
import com.mozzarella.role.MeituanRole;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 【外卖摩托】——右键放置一辆可骑乘的摩托（{@link MotorcycleEntity}），移速高于玩家疾跑。
 * 放置走 {@code RcCarItem} 同款双入口（useOn + 对空 use，冒险模式靠后者），
 * 每人场上数量上限 {@code meituanMotorcycleMaxCount}（默认 1）。
 *
 * <p>骑乘限制在实体侧：默认仅外卖员可骑（{@code meituanMotorcycleOthersCanRide}）。
 * 对局结束由 {@code MeituanDelivery} 统一清场。</p>
 */
public class MotorcycleItem extends Item {

    public MotorcycleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        return tryPlace(serverLevel, player, context.getItemInHand(), Vec3.atBottomCenterOf(pos))
                ? InteractionResult.CONSUME
                : InteractionResult.FAIL;
    }

    /** 对空右键：放在自己脚下（冒险模式放车的唯一入口，同 RcCarItem）。 */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        return tryPlace((ServerLevel) level, player, stack, player.position())
                ? InteractionResultHolder.consume(stack)
                : InteractionResultHolder.fail(stack);
    }

    private boolean tryPlace(ServerLevel serverLevel, Player player, ItemStack stack, Vec3 center) {
        int max = Math.max(1, MozzarellaConfig.get().meituanMotorcycleMaxCount);
        int owned = serverLevel.getEntities(ModEntities.MOTORCYCLE,
                bike -> bike.isOwner(player)).size();
        if (owned >= max) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.motorcycle_max", max), true);
            return false;
        }
        MotorcycleEntity bike = ModEntities.MOTORCYCLE.create(serverLevel);
        if (bike == null) {
            return false;
        }
        bike.moveTo(center.x, center.y, center.z, player.getYRot(), 0);
        if (!serverLevel.noCollision(bike)) {
            return false;
        }
        bike.setOwner(player);
        serverLevel.addFreshEntity(bike);
        serverLevel.playSound(null, center.x, center.y, center.z,
                SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.NEUTRAL, 0.8f, 1.2f);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return true;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.motorcycle.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
