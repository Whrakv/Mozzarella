package com.mozzarella.role.component;

import com.mozzarella.MozzarellaMod;
import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;

/**
 * soyokokoda 的状态组件：技能给的「免疫致盲/失明/缓慢」结束时间。
 * 整合自 Whrakv's Extra Roles，效果不变。
 */
public class SoyokokodaPlayerComponent implements RoleComponent {

    public static final ComponentKey<SoyokokodaPlayerComponent> KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "soyokokoda"),
            SoyokokodaPlayerComponent.class);

    private final Player player;

    /** 技能给的免疫效果结束的游戏刻（world time），-1 表示当前没有免疫。 */
    public long immunityEndTick = -1;

    public SoyokokodaPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer serverPlayer) {
        return serverPlayer == player;
    }

    public boolean isImmune(long gameTime) {
        return immunityEndTick >= gameTime;
    }

    public void sync() {
        if (player != null && !player.level().isClientSide()) {
            KEY.sync(player);
        }
    }

    @Override
    public void init() {
        immunityEndTick = -1;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putLong("immunityEndTick", immunityEndTick);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        immunityEndTick = tag.contains("immunityEndTick") ? tag.getLong("immunityEndTick") : -1;
    }
}
