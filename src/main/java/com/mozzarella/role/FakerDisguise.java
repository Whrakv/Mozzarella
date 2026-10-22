package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.network.FakerGunDisguisePayload;
import com.mozzarella.network.FakerSkinSwapPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 伪造家两套"只改渲染"的伪装的服务端状态：
 * <ul>
 *   <li><b>持枪伪装</b>——开完一枪【伪造枪】后的 3 秒，别人眼里他一直举着左轮；</li>
 *   <li><b>换皮</b>——【欺诈】之后的 15 秒，别人眼里他是假玩家那张脸。</li>
 * </ul>
 *
 * <p>两者都<b>不碰物品、不碰玩家实体</b>，纯粹是发给所有客户端的一条渲染指令。
 * 这既是"伪装期间刀声照旧"的实现前提，也让状态天然可撤销——到点或人一死，
 * 补一条 {@code ticks = 0} 的包就恢复原样。</p>
 */
public final class FakerDisguise {

    /** 玩家 UUID → 持枪伪装的到期 tick（服务器总 tick 计数）。 */
    private static final Map<UUID, Integer> gunUntil = new HashMap<>();
    /** 玩家 UUID → {换成谁的皮肤, 到期 tick}。 */
    private static final Map<UUID, SkinSwap> skinUntil = new HashMap<>();

    private record SkinSwap(UUID skinOwner, int untilTick) {
    }

    private FakerDisguise() {
    }

    // ==================== 持枪伪装 ====================

    /** 开火后调用：起 / 刷新 3 秒伪装（裁定 4：重复开火是刷新，不叠加）。 */
    public static void startGunDisguise(ServerPlayer player, int ticks) {
        MinecraftServer server = player.getServer();
        if (server == null || ticks <= 0) {
            return;
        }
        gunUntil.put(player.getUUID(), server.getTickCount() + ticks);
        broadcast(server, new FakerGunDisguisePayload(player.getUUID(), ticks));
    }

    // ==================== 换皮 ====================

    /** 【欺诈】：让 {@code player} 在所有人眼里变成 {@code skinOwner}，持续 {@code ticks} 刻。 */
    public static void startSkinSwap(ServerPlayer player, UUID skinOwner, int ticks) {
        MinecraftServer server = player.getServer();
        if (server == null || ticks <= 0) {
            return;
        }
        skinUntil.put(player.getUUID(), new SkinSwap(skinOwner, server.getTickCount() + ticks));
        broadcast(server, new FakerSkinSwapPayload(player.getUUID(), skinOwner, ticks));
    }

    // ==================== 收尾 ====================

    /** 每 tick 检查到期。到期就补一条清除包，别指望客户端自己算得准。 */
    public static void serverTick(MinecraftServer server) {
        if (gunUntil.isEmpty() && skinUntil.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        for (Map.Entry<UUID, Integer> entry : new ArrayList<>(gunUntil.entrySet())) {
            if (now >= entry.getValue()) {
                gunUntil.remove(entry.getKey());
                broadcast(server, new FakerGunDisguisePayload(entry.getKey(), 0));
            }
        }
        for (Map.Entry<UUID, SkinSwap> entry : new ArrayList<>(skinUntil.entrySet())) {
            if (now >= entry.getValue().untilTick()) {
                skinUntil.remove(entry.getKey());
                broadcast(server, new FakerSkinSwapPayload(entry.getKey(), null, 0));
            }
        }
    }

    /** 该玩家身上的所有伪装立刻失效（死亡 / 换职业 / 开局重置）。 */
    public static void clear(MinecraftServer server, UUID player) {
        if (gunUntil.remove(player) != null && server != null) {
            broadcast(server, new FakerGunDisguisePayload(player, 0));
        }
        if (skinUntil.remove(player) != null && server != null) {
            broadcast(server, new FakerSkinSwapPayload(player, null, 0));
        }
    }

    /** 开局重置：把上一局残留的伪装全部撤掉。 */
    public static void reset(MinecraftServer server) {
        for (UUID id : new ArrayList<>(gunUntil.keySet())) {
            clear(server, id);
        }
        for (UUID id : new ArrayList<>(skinUntil.keySet())) {
            clear(server, id);
        }
        gunUntil.clear();
        skinUntil.clear();
    }

    private static void broadcast(MinecraftServer server, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }
}
