package com.mozzarella;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.network.VersionInfoPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 进服时的版本对表：客户端和服务端装的不是同一版就提醒一句。
 *
 * <p>模组是"服务端说了算"的写法——职业逻辑、配置、商店全在服务端，客户端只负责画。
 * 版本对不上的典型后果不是崩溃，而是<b>悄悄地不对</b>：新加的职业客户端没有贴图与文本、
 * 新加的网络包客户端不认识（收不到就当没发生）、介绍页里的 {@code ${}} 读的是本地旧配置。
 * 这些都不会报错，只会让人以为"这个功能坏了"。所以进服先报个版本。</p>
 *
 * <h3>两条路</h3>
 * <ol>
 *   <li><b>客户端装了（够新的）本模组</b>：发 {@link VersionInfoPayload}，
 *       由客户端自己比对、自己弹提示（服务端不知道对方是哪一版）。</li>
 *   <li><b>客户端根本收不到这个包</b>（没装本模组，或装的旧到还不认识这个包）：
 *       {@code ServerPlayNetworking.canSend} 会是 false。这时只能走<b>原版通道</b>——
 *       actionbar + 聊天栏，把服务端的版本号直接甩给他，并在服务端日志里记一条。</li>
 * </ol>
 *
 * <p>不在 {@code JOIN} 那一刻就发：<b>要等几十刻</b>。一是 Fabric 的频道注册与玩家自己的
 * 资源加载都要一会儿，太早 {@code canSend} 未必准；二是刚进服那一瞬间屏幕上东西太多，
 * 提示会被冲掉。</p>
 */
public final class VersionCheck {

    /** 本地这一份模组的版本号（{@code fabric.mod.json} 里的 version）。 */
    public static final String VERSION = resolveVersion();

    /** 进服后等多少刻再对表。 */
    private static final int DELAY_TICKS = 60;

    /** 还没到点的玩家 → 剩余刻数。 */
    private static final Map<UUID, Integer> pending = new HashMap<>();

    private VersionCheck() {
    }

    private static String resolveVersion() {
        return FabricLoader.getInstance().getModContainer(MozzarellaMod.MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    /** 在 {@code onInitialize} 里调一次。 */
    public static void register() {
        PayloadTypeRegistry.playS2C().register(VersionInfoPayload.TYPE, VersionInfoPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                pending.put(handler.getPlayer().getUUID(), DELAY_TICKS));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                pending.remove(handler.getPlayer().getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(VersionCheck::serverTick);
    }

    private static void serverTick(MinecraftServer server) {
        if (pending.isEmpty()) {
            return;
        }
        pending.entrySet().removeIf(entry -> {
            if (entry.setValue(entry.getValue() - 1) > 1) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                announce(player);
            }
            return true;
        });
    }

    private static void announce(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, VersionInfoPayload.TYPE)) {
            ServerPlayNetworking.send(player, new VersionInfoPayload(VERSION));
            return;
        }
        // 收不到我们的包 = 没装本模组，或者旧到还不认识它。这两种都值得说一声。
        MozzarellaMod.LOGGER.warn(
                "{} cannot receive mozzarella packets - the client is missing the mod or is too old "
                        + "(server is running {})",
                player.getGameProfile().getName(), VERSION);
        Component warning = Component.translatable("message.mozzarella.version.client_missing", VERSION)
                .withStyle(ChatFormatting.RED);
        player.displayClientMessage(warning, true);
        player.sendSystemMessage(warning);
    }
}
