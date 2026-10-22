package com.mozzarella.role;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 富士犯的职业数据：被喂过苹果的玩家、以及"谁把他们撑死的"都记在富士犯身上
 * （与宿主纵火犯 {@code ArsonistRoleData} 的结构一一对应；宿主那份写死了纵火犯自己，
 * 所以这里必须自备一份，不能借用）。
 *
 * <p>走 {@code RoleData} 而非 CCA（项目约定），字段随宿主同步给客户端——
 * 客户端就是靠这里的数据给"已喂苹果"的玩家上苹果红高亮的。</p>
 */
public class OilCanApplesData extends SimpleRoleData {

    /** 已喂苹果的人数（含去重，供激发门槛判定）。 */
    public int fedCount = 0;
    /** 被喂过苹果的玩家。 */
    public final Set<UUID> fedPlayers = new LinkedHashSet<>();
    /** 撑死归属：受害者 → 富士犯，用于死亡归因。 */
    public final Map<UUID, UUID> stuffedKillers = new HashMap<>();

    public OilCanApplesData(RoleDataContext context) {
        super(context);
    }

    @Nullable
    public static OilCanApplesData of(Player player) {
        return RoleData.getNullable(OilCanApplesData.class, player);
    }

    /** 场上任意一名富士犯的数据（致死归因用）。 */
    @Nullable
    public static OilCanApplesData find(Level level) {
        if (level == null) {
            return null;
        }
        for (Player p : level.players()) {
            OilCanApplesData data = of(p);
            if (data != null) {
                return data;
            }
        }
        return null;
    }

    public boolean isFed(UUID playerId) {
        return playerId != null && fedPlayers.contains(playerId);
    }

    /** 喂一颗红富士；返回是否是新的（重复喂不计数）。 */
    public boolean feed(Player victim) {
        if (victim == null) {
            return false;
        }
        if (fedPlayers.add(victim.getUUID())) {
            fedCount = fedPlayers.size();
            sync();
            return true;
        }
        return false;
    }

    public void setStuffedKiller(UUID victimId, @Nullable UUID killerId) {
        if (victimId == null) {
            return;
        }
        if (killerId == null) {
            stuffedKillers.remove(victimId);
        } else {
            stuffedKillers.put(victimId, killerId);
        }
        sync();
    }

    @Nullable
    public UUID getStuffedKiller(UUID victimId) {
        return victimId == null ? null : stuffedKillers.get(victimId);
    }

    /** 激发后清空计数（人已被撑死，下一轮重新喂）。 */
    public void resetFeeds() {
        fedPlayers.clear();
        fedCount = 0;
        sync();
    }

    public void reset() {
        fedPlayers.clear();
        fedCount = 0;
        stuffedKillers.clear();
        sync();
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("fedCount", fedCount);
        ListTag fed = new ListTag();
        for (UUID id : fedPlayers) {
            fed.add(NbtUtils.createUUID(id));
        }
        tag.put("fedPlayers", fed);
        ListTag stuffed = new ListTag();
        for (Map.Entry<UUID, UUID> entry : stuffedKillers.entrySet()) {
            CompoundTag pair = new CompoundTag();
            pair.putUUID("v", entry.getKey());
            pair.putUUID("k", entry.getValue());
            stuffed.add(pair);
        }
        tag.put("stuffedKillers", stuffed);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        fedCount = tag.contains("fedCount") ? tag.getInt("fedCount") : 0;
        fedPlayers.clear();
        ListTag fed = tag.getList("fedPlayers", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < fed.size(); i++) {
            fedPlayers.add(NbtUtils.loadUUID(fed.get(i)));
        }
        stuffedKillers.clear();
        ListTag stuffed = tag.getList("stuffedKillers", Tag.TAG_COMPOUND);
        for (int i = 0; i < stuffed.size(); i++) {
            CompoundTag pair = stuffed.getCompound(i);
            if (pair.hasUUID("v") && pair.hasUUID("k")) {
                stuffedKillers.put(pair.getUUID("v"), pair.getUUID("k"));
            }
        }
    }
}
