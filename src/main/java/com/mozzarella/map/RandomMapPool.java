package com.mozzarella.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.MapPoolSavePayload;
import com.mozzarella.network.OpenMapPoolPayload;
import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.game.MapManager;
import io.wifi.starrailexpress.game.data.MapConfig;
import io.wifi.starrailexpress.game.data.ServerMapConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * 随机地图池（用户 2026/10/24）：{@code /mzrl:mappool} 给执行者本人打开勾选界面，关掉界面即生效。
 *
 * <p>宿主所有"随机换图"最后都走 {@code MapManager#loadRandomMap}（投票选"随机"、
 * {@code /tmm:switchmap random}、自动换图、{@code /mzrl:randomstart}），
 * {@code mixin/MapManagerRandomPoolMixin} 在那里把候选名单换成 {@link #filter} 的结果。
 * 宿主自己的规则（地图配置里的 canSelect、人数上下限、未列入配置的地图）照常在后面生效。</p>
 *
 * <p>存的是<b>没勾选</b>的地图（世界存档根目录 {@code mozzarella_random_map_pool.json}），
 * 这样之后新加的地图默认就在池子里。一张都没勾时当作没设置，按宿主原规则用全部地图。</p>
 */
public final class RandomMapPool {

    private static final String FILE_NAME = "mozzarella_random_map_pool.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** 不参与随机的地图 id；null = 还没从存档读。 */
    private static Set<String> excluded;

    private RandomMapPool() {
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenMapPoolPayload.TYPE, OpenMapPoolPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MapPoolSavePayload.TYPE, MapPoolSavePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MapPoolSavePayload.TYPE,
                (payload, context) -> context.server().execute(() -> save(context.player(), payload)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> excluded = null);
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        dispatcher.register(Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player == null) {
                        ctx.getSource().sendFailure(Component.translatable("commands.mozzarella.mappool.player_only"));
                        return 0;
                    }
                    open(player);
                    return 1;
                }));
    }

    // ==================== 过滤（mixin 调） ====================

    /** 宿主随机换图的候选名单 → 只留池子里的；过滤完一张不剩就原样返回（当作没设置）。 */
    public static List<String> filter(ServerLevel level, List<String> maps) {
        Set<String> ex = excluded(level.getServer());
        if (ex.isEmpty() || maps == null) {
            return maps;
        }
        List<String> kept = new ArrayList<>(maps.size());
        for (String id : maps) {
            if (!ex.contains(id)) {
                kept.add(id);
            }
        }
        if (kept.isEmpty()) {
            MozzarellaMod.LOGGER.warn("[RandomMapPool] 池子里没有可用地图，按宿主原规则使用全部地图");
            return maps;
        }
        return kept;
    }

    // ==================== 界面 ====================

    private static void open(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Set<String> ex = excluded(player.getServer());
        Map<String, MapConfig.MapEntry> configs = new HashMap<>();
        ServerMapConfig smc = ServerMapConfig.getInstance(level);
        if (smc != null && smc.getMaps() != null) {
            for (MapConfig.MapEntry e : smc.getMaps()) {
                if (e != null && e.id != null) {
                    configs.put(e.id, e);
                }
            }
        }
        boolean allowNotInConfig = SREConfig.instance().allowRandomChooseMapNotInMapConfig;
        List<OpenMapPoolPayload.Entry> entries = new ArrayList<>();
        for (String id : MapManager.getAvailableMaps(level)) {
            MapConfig.MapEntry cfg = configs.get(id);
            String display = cfg == null || cfg.getDisplayName() == null ? "" : cfg.getDisplayName();
            int reason = OpenMapPoolPayload.HOST_OK;
            int min = -1;
            int max = -1;
            if (cfg == null) {
                if (!allowNotInConfig) {
                    reason = OpenMapPoolPayload.HOST_NOT_IN_CONFIG;
                }
            } else if (!cfg.canSelect) {
                reason = OpenMapPoolPayload.HOST_DISABLED;
            } else {
                min = cfg.minCount;
                max = cfg.maxCount;
            }
            entries.add(new OpenMapPoolPayload.Entry(id, display, !ex.contains(id), reason, min, max));
        }
        ServerPlayNetworking.send(player, new OpenMapPoolPayload(entries));
    }

    private static void save(ServerPlayer player, MapPoolSavePayload payload) {
        if (player == null || !player.hasPermissions(2)) {
            return;
        }
        MinecraftServer server = player.getServer();
        List<String> all = MapManager.getAvailableMaps(player.serverLevel());
        Set<String> ex = new LinkedHashSet<>();
        for (String id : payload.excluded()) {
            if (all.contains(id)) {
                ex.add(id);
            }
        }
        excluded = ex;
        write(server, ex);
        int in = all.size() - ex.size();
        Component msg = in <= 0
                ? Component.translatable("commands.mozzarella.mappool.saved_empty").withStyle(ChatFormatting.YELLOW)
                : Component.translatable("commands.mozzarella.mappool.saved", in, all.size())
                        .withStyle(ChatFormatting.GREEN);
        player.displayClientMessage(msg, true);
        MozzarellaMod.LOGGER.info("[RandomMapPool] {} 更新了随机地图池：{}/{} 张参与，排除 {}",
                player.getGameProfile().getName(), in, all.size(), ex);
    }

    // ==================== 存档 ====================

    private static Set<String> excluded(MinecraftServer server) {
        if (excluded == null) {
            excluded = read(server);
        }
        return excluded;
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(FILE_NAME);
    }

    private static Set<String> read(MinecraftServer server) {
        Set<String> out = new LinkedHashSet<>();
        Path p = file(server);
        if (!Files.isRegularFile(p)) {
            return out;
        }
        try {
            JsonObject obj = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), JsonObject.class);
            if (obj != null && obj.has("excluded") && obj.get("excluded").isJsonArray()) {
                obj.getAsJsonArray("excluded").forEach(e -> out.add(e.getAsString()));
            }
        } catch (Exception e) {
            MozzarellaMod.LOGGER.warn("[RandomMapPool] 读取 {} 失败，按全部地图处理", p, e);
        }
        return out;
    }

    private static void write(MinecraftServer server, Set<String> ex) {
        JsonObject obj = new JsonObject();
        JsonArray arr = new JsonArray();
        ex.forEach(arr::add);
        obj.add("excluded", arr);
        try {
            Files.writeString(file(server), GSON.toJson(obj), StandardCharsets.UTF_8);
        } catch (IOException e) {
            MozzarellaMod.LOGGER.warn("[RandomMapPool] 保存 {} 失败", file(server), e);
        }
    }
}
