package com.mozzarella.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.OpenConfigScreenPayload;
import com.mozzarella.network.UploadConfigPayload;
import io.wifi.ConfigCompact.ConfigClassHandler;
import io.wifi.ConfigCompact.annotation.ConfigSync;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.stream.Collectors;

/**
 * 跨（专用）服的配置同步，做法与宿主完全一致。
 *
 * <p>宿主的配置同步链路：服务端把带 {@code @ConfigSync} 的字段编码进 {@code SyncConfigPayload}
 * 发给客户端；客户端由宿主 {@code io.wifi.ConfigCompact.ClientConfigEvents} 注册的<b>通用接收器</b>
 * 按 {@code configId} 调 {@code ConfigClassHandler.recieveConfigPackFromServer} 分发回对应配置类。
 * 由于 {@code nameToClassMap} 是 {@code ConfigClassHandler} 的共享静态表、构造我们的
 * {@link MozzarellaConfig#HANDLER} 时就已登记，<b>客户端侧无需任何额外代码</b>——直接搭宿主接收器的车。</p>
 *
 * <p>本类做服务端触发：</p>
 * <ul>
 *   <li>玩家加入时 {@code HANDLER.syncToClient(player)}（照宿主 {@code SREEventRegister} 的 JOIN 事件）。</li>
 *   <li>{@code /mzrl:config}：给执行玩家发 {@link OpenConfigScreenPayload}，客户端弹出配置界面。</li>
 *   <li>{@code /mzrl:reload}（op 限定）重载配置文件并广播同步
 *       （照宿主 {@code ConfigCommand#reloadConfig}），让专用服改完 {@code config/mozzarella.json}
 *       不重启即可生效并推给所有在线玩家。第 232 项起由 {@code /mzrl:reloadconfig} 改名而来。</li>
 * </ul>
 *
 * <p><b>配置共享（反向 C2S 通道，宿主没有的能力）</b>：宿主的 ConfigCompact 只有服务端→客户端
 * 单向同步，客户端在配置界面里改的值只落在本地 {@code config/mozzarella.json}，服务器与其他玩家
 * 看不到，下次同步还会被服务端旧值覆盖。为此补一条 {@link UploadConfigPayload}（C2S，线格式与宿主
 * {@code SyncConfigPayload.content} 一致）：客户端保存配置界面时上传（见
 * {@code MozzarellaClient} 注册的 cloth-config save 监听器），服务端校验 OP（或单机/局域网房主）后
 * 反射应用到 {@code @ConfigSync} 字段、存盘、再 {@code syncToClient(server)} 广播——OP 在图形界面里
 * 改配置即对全服生效；无权限玩家的上传被驳回并被刷回服务端配置。权限校验思路与宿主
 * {@code RoleManageConfigUI}（客户端发命令、服务端命令 requires(OP) 校验）一致，只是数据量大改走包。</p>
 */
public final class MozzarellaConfigSync {

    /**
     * 服务端正在应用客户端上传的配置（applyFromClient 里的 HANDLER.save()）。
     * 集成服里 save() 会同步触发客户端注册的 save 监听器 → 再次上传，形成回环；
     * 监听器见到此标志直接跳过。volatile 仅为保险，设置与读取都在服务器主线程。
     */
    private static volatile boolean applyingUpload = false;

    private MozzarellaConfigSync() {
    }

    public static boolean isApplyingUpload() {
        return applyingUpload;
    }

    public static void register() {
        // 弹屏包类型（S2C）。在通用初始化里注册，客户端 / 服务端两侧都会执行到
        PayloadTypeRegistry.playS2C().register(OpenConfigScreenPayload.ID, OpenConfigScreenPayload.CODEC);

        // 配置上传包（C2S）：客户端配置界面保存 → 上传服务端应用并广播（配置共享）
        PayloadTypeRegistry.playC2S().register(UploadConfigPayload.TYPE, UploadConfigPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UploadConfigPayload.TYPE, (payload, context) ->
                applyFromClient(context.player(), payload.content()));

        // 玩家加入 → 把服务端当前配置推给该玩家
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            MozzarellaConfig.HANDLER.syncToClient(handler.getPlayer());
            // 2.8.19：公告不再进服自动弹出，改由按键（默认 K）触发，见 MozzarellaNewsRequestPayload。
        });

        // 公告页的开屏包类型（S2C）
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.MozzarellaNewsPayload.TYPE,
                com.mozzarella.network.MozzarellaNewsPayload.CODEC);
        // 按键请求公告（C2S）：玩家按 K → 服务端回一条 manual=true 的开屏包
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.MozzarellaNewsRequestPayload.TYPE,
                com.mozzarella.network.MozzarellaNewsRequestPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.MozzarellaNewsRequestPayload.TYPE,
                (payload, context) -> context.server().execute(() ->
                        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                                context.player(),
                                new com.mozzarella.network.MozzarellaNewsPayload(true))));

        // /mzrl:config（开界面） + /mzrl:reload（重载+广播）
        // 第 249 项：把 registryAccess（CommandBuildContext）递给命令构建——
        // `/mzrl:id … set` 用的是原版的文本组件参数（ComponentArgument.textComponent(ctx)），
        // 和 /title、/tellraw 同一套解析。
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher, registryAccess));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher,
            net.minecraft.commands.CommandBuildContext registryAccess) {
        // 第 19 项：命令根改成 /mzrl:xxx（照宿主 /nametag:add 那种写法）；这个 tree 只是把子命令
        // 攒在一起，函数末尾会逐个注册到顶层，所以这里写的字面量就是最终命令名。
        // 第 19 项：命令根改成 /mzrl:xxx（照宿主 /nametag:add 那种写法），每个子命令各自注册成顶层指令。
        // /mzrl:config：给执行玩家发弹屏包，客户端打开职业配置界面
        dispatcher.register(Commands.literal("mzrl:config")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayer();
                            if (player == null) {
                                ctx.getSource().sendFailure(
                                        Component.translatable("commands.mozzarella.config.player_only"));
                                return 0;
                            }
                            ServerPlayNetworking.send(player, new OpenConfigScreenPayload());
                            return 1;
                        }));
                // /mzrl:reload：重载配置文件并广播同步（op 限定）
                // 第 232 项（用户 10/1）：原名 /mzrl:reloadconfig → 改短为 /mzrl:reload。
                // 注意：这只改**命令字面量**，与"客户端配置界面改完自动上行"那条路无关——
                // 那条路是数据包（UploadConfigPayload C2S → applyFromClient），不经过命令。
        dispatcher.register(Commands.literal("mzrl:reload")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> {
                            MozzarellaConfig.HANDLER.load();
                            if (ctx.getSource().getServer() != null) {
                                MozzarellaConfig.HANDLER.syncToClient(ctx.getSource().getServer());
                                io.wifi.starrailexpress.shop.ShopPriceSyncServer.resyncAll(
                                        ctx.getSource().getServer());
                            }
                            ctx.getSource().sendSuccess(
                                    () -> Component.translatable("commands.mozzarella.config.reload"), true);
                            MozzarellaMod.LOGGER.info("Reloaded mozzarella config by {}",
                                    ctx.getSource().getTextName());
                            return 1;
                        }));
                // 第 232 项（用户 10/1 的新命令树）：命令根本身"解析为命令不完整"——
                // start = 原 /mzrl:vote（发起角色投票），end = 手动结算，weight = 原 weights（列出可投职业的当前权重）
        dispatcher.register(Commands.literal("mzrl:vote")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("start")
                                .executes(ctx -> {
                                    if (ctx.getSource().getServer() == null) {
                                        return 0;
                                    }
                                    if (com.mozzarella.vote.RoleVoteManager.start(ctx.getSource().getServer())) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.translatable("commands.mozzarella.vote.start"), true);
                                        return 1;
                                    }
                                    ctx.getSource().sendFailure(
                                            Component.translatable("commands.mozzarella.vote.already"));
                                    return 0;
                                }))
                        .then(Commands.literal("end")
                                .executes(ctx -> {
                                    if (ctx.getSource().getServer() == null) {
                                        return 0;
                                    }
                                    if (!com.mozzarella.vote.RoleVoteManager.isActive()) {
                                        ctx.getSource().sendFailure(
                                                Component.translatable("commands.mozzarella.vote.none"));
                                        return 0;
                                    }
                                    com.mozzarella.vote.RoleVoteManager.end(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("commands.mozzarella.vote.ended"), true);
                                    return 1;
                                }))
                        // 原 /mzrl:vote weights（第 232 项改名 weight）：列出所有可投职业的当前权重
                        .then(Commands.literal("weight")
                                .executes(ctx -> com.mozzarella.vote.RoleVoteManager.printWeights(ctx.getSource()))));
        // /mzrl:poll：局外职业投票（纯统计，人人可开；子命令见 PollCommands）
        dispatcher.register(com.mozzarella.poll.PollCommands.build("mzrl:poll"));
        // /mzrl:id：玩家自己改 ID 外观（前后缀 / 颜色 / 渐变 / 样式 / 从队伍继承）
        // 第 249 项：`set` 收原版文本组件，所以构建时要 registryAccess
        dispatcher.register(com.mozzarella.id.PlayerIdCommands.build("mzrl:id", registryAccess));
        // /mzrl:weight：查看某职业当前权重（用户 9/30 新增；宿主 /setRoleWeight 只能写，没有查询形式）
        com.mozzarella.command.WeightCommand.register(dispatcher, "mzrl:weight");
        // /mzrl:news：查看本版本更新公告（用户 9/30 新增的公告系统，**无需权限**）
        com.mozzarella.command.NewsCommand.register(dispatcher, "mzrl:news");
        // /mzrl:task <种类> [<玩家>]：调试用——直接给某人发一条小游戏任务（第 207 项，OP 限定）
        com.mozzarella.command.TaskCommand.register(dispatcher, "mzrl:task");
        // /mzrl:randomstart [模式] [分钟]：随机换图并立即开局（= tmm:switchmap random + tmm:start，OP 限定）
        com.mozzarella.command.RandomStartCommand.register(dispatcher, "mzrl:randomstart");
        // /mzrl:mappool：给执行者打开随机地图池勾选界面，关掉即生效（OP 限定）
        com.mozzarella.map.RandomMapPool.registerCommand(dispatcher, "mzrl:mappool");
                // /mzrl:setmode <模式id>：只设置"下一局"的模式（写入 MapVoting 预设，
                // 等下一次投票轮/开局生效），不立即开始游戏。参考宿主 /tmm:votemap setmode（op 限定）。
        dispatcher.register(Commands.literal("mzrl:setmode")
                        .requires(source -> source.hasPermission(2))
                        // 第 232 项（用户 10/1 的新命令树）：random_loose = 原 loose_random
                        // /mzrl:setmode random_loose：随机抽一个亡命模式作为"下一局"预设
                        // （不立即开局；与已移除的 /mzrl:loose_random 同一随机池：宿主亡命徒 + 亡命凑so + 恋跳恋）
                        .then(Commands.literal("random_loose")
                                .executes(ctx -> {
                                    io.wifi.starrailexpress.api.GameMode[] modes = {
                                            io.wifi.starrailexpress.api.SREGameModes.LOOSE_ENDS,
                                            com.mozzarella.role.LooseSoyokokodaGameMode.instance,
                                            com.mozzarella.role.LooseKoishiGameMode.instance
                                    };
                                    io.wifi.starrailexpress.api.GameMode chosen =
                                            modes[ctx.getSource().getLevel().getRandom().nextInt(modes.length)];
                                    String presetPath = null;
                                    for (java.util.Map.Entry<ResourceLocation,
                                            io.wifi.starrailexpress.api.GameMode> entry
                                            : io.wifi.starrailexpress.api.SREGameModes.GAME_MODES.entrySet()) {
                                        if (entry.getValue() == chosen) {
                                            presetPath = entry.getKey().getPath();
                                            break;
                                        }
                                    }
                                    if (presetPath == null) {
                                        String available = io.wifi.starrailexpress.api.SREGameModes.GAME_MODES.keySet()
                                                .stream()
                                                .map(ResourceLocation::getPath)
                                                .sorted()
                                                .collect(Collectors.joining(", "));
                                        ctx.getSource().sendFailure(Component.translatable(
                                                "commands.mozzarella.setmode.invalid", "random_loose", available));
                                        return 0;
                                    }
                                    io.wifi.starrailexpress.game.voting.MapVotingManager.getInstance()
                                            .setPresetGameMode(presetPath);
                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                            "commands.mozzarella.setmode.random_loose", chosen.getName()), true);
                                    return 1;
                                }))
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    io.wifi.starrailexpress.api.SREGameModes.GAME_MODES.keySet().stream()
                                            .map(ResourceLocation::getPath)
                                            .sorted()
                                            .forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String mode = StringArgumentType.getString(ctx, "mode");
                                    io.wifi.starrailexpress.game.voting.MapVotingManager manager =
                                            io.wifi.starrailexpress.game.voting.MapVotingManager.getInstance();
                                    if (!manager.isValidGameMode(mode)) {
                                        String available = io.wifi.starrailexpress.api.SREGameModes.GAME_MODES.keySet()
                                                .stream()
                                                .map(ResourceLocation::getPath)
                                                .sorted()
                                                .collect(Collectors.joining(", "));
                                        ctx.getSource().sendFailure(Component.translatable(
                                                "commands.mozzarella.setmode.invalid", mode, available));
                                        return 0;
                                    }
                                    manager.setPresetGameMode(mode);
                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                            "commands.mozzarella.setmode.success", mode), true);
                                    return 1;
                                })));
        // 第 232 项（用户 10/1 的新命令树）：/mzrl:loose_random **整个移除**（"不再需要"）——
        // 要随机抽一个亡命模式当下一局预设，用 /mzrl:setmode random_loose（同一随机池）。
    }

    // ==================== 配置共享：客户端上传 → 服务端应用并广播 ====================

    /**
     * 把当前配置实例的全部 {@code @ConfigSync} 字段编码为宿主 {@code SyncConfigPayload.content}
     * 同款 JSON（{@code SyncInfo} 列表）。客户端上传与服务端广播用同一线格式。
     */
    public static String encodeSyncFields() {
        ArrayList<ConfigClassHandler.SyncInfo> infos = new ArrayList<>();
        MozzarellaConfig instance = MozzarellaConfig.get();
        for (Field field : MozzarellaConfig.class.getDeclaredFields()) {
            ConfigSync annotation = field.getAnnotation(ConfigSync.class);
            if (annotation == null || !annotation.shouldSync()) {
                continue;
            }
            try {
                field.setAccessible(true);
                infos.add(new ConfigClassHandler.SyncInfo(field.getName(), field.get(instance)));
            } catch (Exception e) {
                MozzarellaMod.LOGGER.error("Unable to encode config field {}", field.getName(), e);
            }
        }
        return ConfigClassHandler.gson.toJson(infos);
    }

    /** 校验上传者权限，应用其配置到服务端实例，存盘并广播给所有在线玩家。 */
    private static void applyFromClient(ServerPlayer player, String content) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        // 与宿主管理界面同一门槛：OP 2 级；单机/局域网房主即使没开作弊也放行
        boolean allowed = player.hasPermissions(2)
                || server.isSingleplayerOwner(player.getGameProfile());
        if (!allowed) {
            player.sendSystemMessage(
                    Component.translatable("commands.mozzarella.config.upload_denied"));
            // 把服务端配置刷回去，覆盖其本地改动的内存视图（本地文件仍是他自己的）
            MozzarellaConfig.HANDLER.syncToClient(player);
            return;
        }
        int applied = applySyncFields(content);
        if (applied < 0) {
            player.sendSystemMessage(
                    Component.translatable("commands.mozzarella.config.upload_bad"));
            return;
        }
        applyingUpload = true;
        try {
            MozzarellaConfig.HANDLER.save(); // 持久化到服务端 config/mozzarella.json
        } finally {
            applyingUpload = false;
        }
        MozzarellaConfig.HANDLER.syncToClient(server); // 广播给所有在线玩家
        io.wifi.starrailexpress.shop.ShopPriceSyncServer.resyncAll(server); // 刷新商店价格表
        player.sendSystemMessage(Component.translatable("commands.mozzarella.config.upload_ok"));
        MozzarellaMod.LOGGER.info("Applied config uploaded by {} ({} fields), saved and synced to all players",
                player.getGameProfile().getName(), applied);
    }

    /**
     * 把上传的 JSON 应用到服务端配置实例。做法是宿主
     * {@code ConfigClassHandler.recieveConfigPackFromServer} 的服务端版（那个方法
     * {@code @Environment(CLIENT)}，专用服上会被 loader 剥离，不能直接调），
     * 且只接受带 {@code @ConfigSync} 的字段——不给客户端注入任意字段的机会。
     *
     * @return 应用成功的字段数；JSON 整体不合法返回 -1
     */
    private static int applySyncFields(String content) {
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(content);
        } catch (Exception e) {
            return -1;
        }
        if (!parsed.isJsonArray()) {
            return -1;
        }
        MozzarellaConfig instance = MozzarellaConfig.get();
        int applied = 0;
        for (JsonElement info : parsed.getAsJsonArray()) {
            try {
                if (!info.isJsonObject()) {
                    continue;
                }
                JsonObject obj = info.getAsJsonObject();
                if (!obj.has("fieldName")) {
                    continue;
                }
                Field field = MozzarellaConfig.class.getDeclaredField(
                        obj.get("fieldName").getAsString());
                ConfigSync annotation = field.getAnnotation(ConfigSync.class);
                if (annotation == null || !annotation.shouldSync()) {
                    continue;
                }
                field.setAccessible(true);
                field.set(instance,
                        ConfigClassHandler.gson.fromJson(obj.get("fieldContent"), field.getType()));
                applied++;
            } catch (Exception e) {
                MozzarellaMod.LOGGER.error("Failed to apply uploaded config field: {}", info, e);
            }
        }
        return applied;
    }
}
