package com.mozzarella.poll;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * <b>存档级</b>的投票管理员名单（随存档走：复制存档就带走了）。
 *
 * <p>另一份是<b>服务器级</b>的，存在 {@code config/mozzarella_role_poll.json} 里（跨存档通用）。
 * 两边的生效关系见 {@link RolePollManager#isVoteAdmin}：两边取并集，冲突时以服务器级为准。</p>
 */
public class PollAdminData extends SavedData {

    /**
     * 存档级数据的键名（{@code <存档>/data/mozzarella_poll_admins.dat}）。
     *
     * <p>⚠️ <b>不要改这个名字</b>，也不要把 {@code admins} 这个 NBT 键改名——它们就是存档键，
     * 改了等于让老存档里的管理员名单凭空消失（第 42 项：投票管理员数据必须跨模组更新存活）。
     * 要加字段只能往上加。</p>
     */
    private static final String DATA_NAME = "mozzarella_poll_admins";

    private final Set<UUID> admins = new LinkedHashSet<>();

    public static PollAdminData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PollAdminData::new, PollAdminData::load, DataFixTypes.LEVEL),
                DATA_NAME);
    }

    public static PollAdminData load(CompoundTag tag, HolderLookup.Provider provider) {
        PollAdminData data = new PollAdminData();
        ListTag list = tag.getList("admins", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                data.admins.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // 坏 UUID 跳过，别让整份名单读不进来
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (UUID id : admins) {
            list.add(StringTag.valueOf(id.toString()));
        }
        tag.put("admins", list);
        return tag;
    }

    /** 可直接改的集合；改完记得 {@link #setDirty()}。 */
    public Set<UUID> admins() {
        return admins;
    }
}
