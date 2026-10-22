package com.mozzarella.role;

import io.wifi.starrailexpress.content.block.SmallDoorBlock;
import io.wifi.starrailexpress.content.block_entity.SmallDoorBlockEntity;
import io.wifi.starrailexpress.index.TMMSounds;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 魔女化的可可徒手右键门 = 撬棍效果：直接撬开并炸掉门锁。
 *
 * <p>照宿主 {@code CrowbarItem#useOn} 的做法走：点击位置不是门就往下找一格（门是两格高，
 * 方块实体在下半格），然后播撬门音效、开门、{@code blast()} 永久破坏门锁。</p>
 *
 * <p>不消耗物品也不吃撬棍冷却——这是她魔女化后的身体能力，不是道具。</p>
 */
public final class CocoWitchDoor {

    private CocoWitchDoor() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level.isClientSide || hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            if (!(player instanceof ServerPlayer coco) || !CocoLogic.isWitchActive(coco)) {
                return InteractionResult.PASS;
            }
            // 手上拿着东西时不抢原本的交互（比如她仍可正常用其它道具）。
            if (!player.getItemInHand(hand).isEmpty()) {
                return InteractionResult.PASS;
            }
            return pry(level, coco, hitResult.getBlockPos());
        });
    }

    /** 撬开指定位置的门；不是门则放行。 */
    private static InteractionResult pry(Level level, ServerPlayer coco, BlockPos clicked) {
        BlockPos pos = clicked;
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof SmallDoorBlockEntity)) {
            // 门是两格高，方块实体挂在下半格。
            pos = pos.below();
            entity = level.getBlockEntity(pos);
            if (!(entity instanceof SmallDoorBlockEntity)) {
                return InteractionResult.PASS;
            }
        }
        SmallDoorBlockEntity door = (SmallDoorBlockEntity) entity;
        if (door.isBlasted()) {
            return InteractionResult.PASS;
        }

        level.playSound(null, clicked, TMMSounds.ITEM_CROWBAR_PRY, SoundSource.BLOCKS, 2.5F, 0.8F);
        coco.swing(InteractionHand.MAIN_HAND, true);

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SmallDoorBlock sb && !sb.isOpen(state)) {
            sb.open(state, level, door, clicked);
        }
        door.blast();
        return InteractionResult.SUCCESS;
    }
}
