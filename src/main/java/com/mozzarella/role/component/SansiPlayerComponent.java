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
 * 三四的状态组件：被动「第六感」一局只能触发一次，用这个标记有没有用过。
 * 整合自 Whrakv's Extra Roles，效果不变。
 */
public class SansiPlayerComponent implements RoleComponent {

    public static final ComponentKey<SansiPlayerComponent> KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sansi"),
            SansiPlayerComponent.class);

    private final Player player;

    /** 这一局有没有已经用掉第六感的免死机会。 */
    public boolean usedSixthSense;

    public SansiPlayerComponent(Player player) {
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

    public void sync() {
        if (player != null && !player.level().isClientSide()) {
            KEY.sync(player);
        }
    }

    @Override
    public void init() {
        usedSixthSense = false;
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
        tag.putBoolean("usedSixthSense", usedSixthSense);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        usedSixthSense = tag.getBoolean("usedSixthSense");
    }
}
