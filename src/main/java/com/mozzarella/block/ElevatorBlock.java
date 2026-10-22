package com.mozzarella.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 电梯间（1.13 计划第八节）。
 *
 * <p>站在方块上按跳跃传送到同组上一层电梯间、按潜行传送到下一层（5 秒冷却/玩家）。
 * 传送与冷却逻辑在 {@link com.mozzarella.role.ElevatorLogic}；同组关系由
 * {@link ElevatorBlockEntity}（NBT 持久化）保存，用【电梯绑定工具】绑定。</p>
 *
 * <p>Bug 修复 64：必须实现 {@link EntityBlock} 提供方块实体——此前缺失导致
 * {@code level.getBlockEntity} 恒为 null，绑定/传送全部失效。</p>
 */
public class ElevatorBlock extends Block implements EntityBlock {

    public ElevatorBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.0F)
                .sound(SoundType.METAL)
                .noOcclusion());
    }

    /** 不挡视线、不产生实体形状，玩家可以站进方块内。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElevatorBlockEntity(pos, state);
    }
}
