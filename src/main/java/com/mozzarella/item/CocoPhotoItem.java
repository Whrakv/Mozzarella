package com.mozzarella.item;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 【泽渡可可的照片】——右键贴在任何地方的自拍照。
 *
 * <p>贴上去的实现是原版展示框装一张照片：墙面、地板、天花板都能贴，且自带原版的
 * 破坏/掉落行为，不必自写实体与渲染。</p>
 *
 * <p><b>为什么走 {@code use} 而不是 {@code useOn}</b>：对局里玩家是冒险模式，而 vanilla 的
 * {@code ItemStack#useOn}（位于 {@code Item#useOn} 之上）会先检查 {@code mayBuild} 与物品的
 * {@code CanPlaceOn} 组件，不通过就直接返回 PASS，<b>根本不会调到 {@code Item#useOn}</b>。
 * 而 {@code Item#use} 不受建造权限约束，且 vanilla 正是在 {@code useItemOn} 返回 PASS 后继续
 * 调用它，所以改为在这里自己做一次射线检测来定位贴附面。</p>
 *
 * <p>后续阶段里，它还会是"代播"的钥匙——用照片右键直播设备可让可可以固定音频代为开播。</p>
 */
public class CocoPhotoItem extends Item {

    /** 贴附距离（格），与原版方块交互距离一致。 */
    private static final double REACH = 4.5;

    public CocoPhotoItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack photo = player.getItemInHand(hand);
        HitResult hit = player.pick(REACH, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(photo);
        }
        Direction face = blockHit.getDirection();
        BlockPos framePos = blockHit.getBlockPos().relative(face);

        ItemFrame frame = new ItemFrame(level, framePos, face);
        if (!frame.survives()) {
            return InteractionResultHolder.fail(photo);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(photo);
        }

        frame.setItem(new ItemStack(this), false);
        level.addFreshEntity(frame);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, framePos);
        if (!player.getAbilities().instabuild) {
            photo.shrink(1);
        }
        return InteractionResultHolder.consume(photo);
    }

    /** 保留方块面右键路径：非冒险模式下 vanilla 会先走这里，行为与 {@link #use} 一致。 */
    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        // 交给 use 统一处理，避免两条路径各写一份放置逻辑。
        return use(context.getLevel(), player, context.getHand()).getResult();
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.coco_photo.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }

}
