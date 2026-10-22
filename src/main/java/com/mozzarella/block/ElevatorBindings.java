package com.mozzarella.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 电梯绑定组的<b>mod 侧持久化</b>（1.13.1.9，修复"地图重置后电梯失绑"）。
 *
 * <h3>为什么还要存一份</h3>
 * <p>绑定关系原本只写在每个电梯间的方块实体（{@link ElevatorBlockEntity}）NBT 里。而 SRE 每局
 * <b>重置地图</b>时会用原始地图模板重建区域内的方块——电梯方块连同它的方块实体一起被换成了
 * 模板里的"全新空壳"，玩家绑好的成员表就这么被覆盖掉了（表现为：重置后电梯不再联动、需要重新绑定）。</p>
 *
 * <p>这份 {@link SavedData} 存在世界的 {@code data/} 目录下，<b>不参与地图区域的重建</b>，
 * 因此重置之后仍然完好。配合宿主的 {@code OnTrainAreaHaveReseted} 事件（重置完成时触发），
 * 我们能在地图重建完成后按坐标把成员表<b>重新写回</b>那些电梯方块实体——电梯组关系自动恢复，
 * 不需要玩家重新绑定。</p>
 *
 * <p>传送时也会兜底：某台电梯的方块实体若没有成员表（例如被别的机制换过方块），
 * 会先用这里存的那份回填再判定（见 {@code ElevatorLogic#membersAt}）。</p>
 */
public class ElevatorBindings extends SavedData {

    private static final String DATA_NAME = "mozzarella_elevator_bindings";

    /** 全部电梯组；每组是一串成员坐标（含彼此，按绑定顺序）。 */
    private final List<List<BlockPos>> groups = new ArrayList<>();

    public static ElevatorBindings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ElevatorBindings::new, ElevatorBindings::load, DataFixTypes.LEVEL),
                DATA_NAME);
    }

    public static ElevatorBindings load(CompoundTag tag, HolderLookup.Provider provider) {
        ElevatorBindings data = new ElevatorBindings();
        ListTag groupList = tag.getList("groups", Tag.TAG_LIST);
        for (int i = 0; i < groupList.size(); i++) {
            Tag element = groupList.get(i);
            if (!(element instanceof ListTag members)) {
                continue;
            }
            List<BlockPos> group = new ArrayList<>();
            for (int j = 0; j < members.size(); j++) {
                if (members.get(j) instanceof LongTag longTag) {
                    group.add(BlockPos.of(longTag.getAsLong()));
                }
            }
            if (!group.isEmpty()) {
                data.groups.add(group);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag groupList = new ListTag();
        for (List<BlockPos> group : groups) {
            ListTag members = new ListTag();
            for (BlockPos pos : group) {
                members.add(LongTag.valueOf(pos.asLong()));
            }
            groupList.add(members);
        }
        tag.put("groups", groupList);
        return tag;
    }

    /** 全部组的只读快照（自愈回写时遍历用）。 */
    public List<List<BlockPos>> groups() {
        return List.copyOf(groups);
    }

    /**
     * 记录一个组：先把"与该组有任何重叠坐标"的旧组全部去掉（重新绑定同一批电梯视为覆盖），
     * 再加入新组。这样反复绑定同一组电梯不会在表里堆出互相矛盾的旧记录。
     */
    public void record(List<BlockPos> group) {
        if (group == null || group.isEmpty()) {
            return;
        }
        List<BlockPos> copy = List.copyOf(group);
        groups.removeIf(existing -> existing.stream().anyMatch(copy::contains));
        if (!groups.contains(copy)) {
            groups.add(copy);
        }
        setDirty();
    }

    /** 该坐标所属的那一组（没有则返回空表）。 */
    public List<BlockPos> groupOf(BlockPos pos) {
        if (pos == null) {
            return List.of();
        }
        for (List<BlockPos> group : groups) {
            if (group.contains(pos)) {
                return group;
            }
        }
        return List.of();
    }

    /** 开局 / 换图时清空（可选，目前不主动调用——换图后坐标对不上时靠方块实体存在性自然跳过）。 */
    public void clearAll() {
        if (!groups.isEmpty()) {
            groups.clear();
            setDirty();
        }
    }
}
