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

    /** 黑月大剑附着了黑夜气息：下一次攻击蓄力加快，满蓄则放剑气。用掉（或死亡/换局）即清除。 */
    public boolean nightInfused;

    /** 黑夜气息到期的游戏刻（只在服务端用、不同步）；0 = 不限时。 */
    public long nightInfusedUntil;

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
        nightInfused = false;
        nightInfusedUntil = 0;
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
        tag.putBoolean("nightInfused", nightInfused);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        usedSixthSense = tag.getBoolean("usedSixthSense");
        nightInfused = tag.getBoolean("nightInfused");
    }
}
