package com.mozzarella.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.wifi.starrailexpress.api.GameMode;
import io.wifi.starrailexpress.api.SREGameModes;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.command.argument.GameModeArgumentType;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.voting.MapVotingManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /mzrl:randomstart [模式] [开局分钟]}：随机换一张地图并立即开局（用户 2026/10/24）。
 *
 * <p>就是把宿主的两条指令合成一条：先 {@code tmm:switchmap random}，再 {@code tmm:start <模式> [分钟]}
 * ——与 {@code /tmm:votemap} 投票结果为"随机"时宿主自己走的路一样。两条都用<b>执行者自己的身份</b>跑，
 * 宿主那两条的权限设置照常生效。</p>
 *
 * <p>宿主的随机换图不看模式，而 {@code tmm:start} 会拒绝"地图不支持该模式"的组合；
 * 所以随到不支持的地图就再随一次，最多 {@link #MAX_TRIES} 次。</p>
 */
public final class RandomStartCommand {

    private static final int MAX_TRIES = 10;

    private RandomStartCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        dispatcher.register(Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> run(ctx, SREGameModes.MURDER, -1))
                .then(Commands.argument("gameMode", GameModeArgumentType.gameMode())
                        .executes(ctx -> run(ctx,
                                GameModeArgumentType.getGameModeArgument(ctx, "gameMode"), -1))
                        .then(Commands.argument("startTimeInMinutes", IntegerArgumentType.integer(1))
                                .executes(ctx -> run(ctx,
                                        GameModeArgumentType.getGameModeArgument(ctx, "gameMode"),
                                        IntegerArgumentType.getInteger(ctx, "startTimeInMinutes"))))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, GameMode mode, int minutes) {
        CommandSourceStack source = ctx.getSource();
        if (SREGameWorldComponent.KEY.get(source.getLevel()).isRunning() || GameUtils.isStartingGame) {
            source.sendFailure(Component.translatable("commands.mozzarella.randomstart.running"));
            return 0;
        }
        if (MapVotingManager.getInstance().isVotingActive()) {
            source.sendFailure(Component.translatable("commands.mozzarella.randomstart.voting"));
            return 0;
        }
        var dispatcher = source.getServer().getCommands().getDispatcher();
        AreasWorldComponent areas = AreasWorldComponent.KEY.get(source.getLevel());
        String modePath = mode.identifier.getPath();
        boolean checkMode = !mode.identifier.equals(SREGameModes.MOB_RIOT_MODE_ID);
        boolean found = false;
        for (int i = 0; i < MAX_TRIES && !found; i++) {
            int result;
            try {
                // 静默跑：重随时不刷屏，结果由下面统一报告
                result = dispatcher.execute("tmm:switchmap random", source.withSuppressedOutput());
            } catch (CommandSyntaxException e) {
                result = -1;
            }
            if (result <= 0) {
                source.sendFailure(Component.translatable("commands.mozzarella.randomstart.no_map"));
                return 0;
            }
            found = !checkMode || areas.gameModes == null || areas.gameModes.isEmpty()
                    || areas.gameModes.contains(modePath);
        }
        if (!found) {
            source.sendFailure(Component.translatable("commands.mozzarella.randomstart.no_map_for_mode",
                    mode.getName(), MAX_TRIES));
            return 0;
        }
        String mapName = areas.mapName == null ? "?" : areas.mapName;
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.randomstart.map", mapName), true);
        String start = "tmm:start " + mode.identifier + (minutes > 0 ? " " + minutes : "");
        try {
            return dispatcher.execute(start, source);
        } catch (CommandSyntaxException e) {
            source.sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
    }
}
