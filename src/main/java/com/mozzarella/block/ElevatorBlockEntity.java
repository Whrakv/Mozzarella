package com.mozzarella.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 电梯间的方块实体：保存<b>同一电梯组的全部成员位置</b>（含自己），NBT 持久化——
 * 服务器重启后电梯组关系不丢。
 *
 * <p>每个成员都存一份完整组表（电梯组不会很大，冗余换取查询 O(1)），
 * 绑定时由 {@link com.mozzarella.role.ElevatorLogic} 统一写入。</p>
 */
public class ElevatorBlockEntity extends BlockEntity {

    /** 组成员（BlockPos，含自己）。 */
    private List<BlockPos> members = new ArrayList<>();

    public ElevatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ELEVATOR_ENTITY, pos, state);
    }

    public List<BlockPos> members() {
        return members;
    }

    public void setMembers(List<BlockPos> group) {
        this.members = new ArrayList<>(group);
        setChanged();
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        ListTag list = new ListTag();
        for (BlockPos pos : members) {
            list.add(LongTag.valueOf(pos.asLong()));
        }
        tag.put("members", list);
    }

    @Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        members.clear();
        if (tag.contains("members", Tag.TAG_LIST)) {
            ListTag list = tag.getList("members", Tag.TAG_LONG);
            for (int i = 0; i < list.size(); i++) {
                members.add(BlockPos.of(((LongTag) list.get(i)).getAsLong()));
            }
        }
    }
}
