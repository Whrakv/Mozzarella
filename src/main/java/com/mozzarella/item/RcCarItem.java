package com.mozzarella.item;

import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.RcCarEntity;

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
 * 【“镜头”小车】物品——右键放置摄影车实体（车头朝向放置者视线方向），
 * 之后用【摄影车遥控器】开始遥控。
 *
 * <p>放置有两条入口（照宿主轮椅 {@code WheelchairItem} 的做法）：</p>
 * <ul>
 *   <li>{@link #useOn}：对方块右键，放在点击面外侧——仅生存/创造可用；</li>
 *   <li>{@link #use}：对空右键，放在自己脚下——<b>冒险模式的唯一入口</b>：冒险模式下原版
 *       {@code ServerPlayerGameMode.useItemOn} 因 {@code mayBuild()==false} 直接跳过 {@code useOn}，
 *       但 {@code use()} 不受建造权限限制（对局玩家都是冒险模式，没有这条就放不了车）。
 *       放置前用 {@code noCollision} 校验空间。</li>
 * </ul>
 */
public class RcCarItem extends Item {

    public RcCarItem(Properties properties) {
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

    /** 对空右键：放在自己脚下（冒险模式放车的唯一入口，参考宿主轮椅）。 */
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

    /** 公共放置流程：冷却/台数上限/空间校验通过后生成小车。 */
    private boolean tryPlace(ServerLevel serverLevel, Player player, ItemStack stack, Vec3 center) {
        // 再部署冷却（稀音【回收】后 15s 可配）：物品冷却期间不能放
        if (player.getCooldowns().isOnCooldown(this)) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.redeploy_cooldown"), true);
            return false;
        }
        // 同时部署台数上限（可配，默认 2）
        int max = Math.max(1, com.mozzarella.config.MozzarellaConfig.get().rcCarMaxPerPlayer);
        int owned = serverLevel.getEntities(ModEntities.RC_CAR,
                car -> car.isOwner(player)).size();
        if (owned >= max) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.max_reached", max), true);
            return false;
        }

        RcCarEntity car = ModEntities.RC_CAR.create(serverLevel);
        if (car == null) {
            return false;
        }
        car.moveTo(center.x, center.y, center.z, player.getYRot(), 0);
        // 放置点被方块占用（如脚下半格/墙缝）：不放（照轮椅的 noCollision 校验，仅方块碰撞）
        if (!serverLevel.noCollision(car)) {
            return false;
        }
        car.setOwner(player);
        serverLevel.addFreshEntity(car);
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
        ModTooltips.addDesc(tooltip, "item.mozzarella.rc_car.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
