package com.mozzarella.poll;

import java.util.List;
import java.util.UUID;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /mzrl:poll} 的指令树（局外职业投票）。第 232 项（用户 10/1 的新命令树）：
 *
 * <pre>
 * /mzrl:poll                        命令不完整（根不带执行体）
 * /mzrl:poll start                  打开投票界面（人人）——原 /mzrl:poll
 * /mzrl:poll result                 聊天栏排行（票数可见性同界面；管理员额外看到"谁投的"）
 * /mzrl:poll reset                  清空全部票并重新开放本轮（OP）
 * /mzrl:poll end                    结束本轮投票：所有人可见票数、谁都不能再投（投票管理员或 OP）
 * /mzrl:poll admin                  命令不完整（根不带执行体）
 * /mzrl:poll admin list             查看当前生效的投票管理员名单
 * /mzrl:poll admin add &lt;玩家&gt;          指定管理员（OP；默认服务器级，单机/局域网自动落到存档级）
 * /mzrl:poll admin add &lt;玩家&gt; save     同上，明确写成存档级
 * /mzrl:poll admin add &lt;玩家&gt; server   同上，<b>强制服务器级</b>：单机/局域网无法生效时命令失败
 * /mzrl:poll admin remove &lt;玩家&gt; [save|server]  撤销管理员（三种层级同上）
 * /mzrl:poll admin clear            清空<b>所有</b>名单（服务器级 + 存档级）
 * /mzrl:poll admin clear save       只清存档级
 * /mzrl:poll admin clear server     只清服务器级（无法生效时命令失败）
 * </pre>
 */
public final class PollCommands {

    private PollCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build(String root) {
        return Commands.literal(root)
                // 第 232 项：根不带执行体 → 只打 /mzrl:poll 显示"命令不完整"；打开界面挪到 start
                .then(Commands.literal("start")
                        .executes(PollCommands::open))
                // /mzrl:poll result：把排行打到聊天栏
                .then(Commands.literal("result")
                        .executes(ctx -> RolePollManager.printResult(ctx.getSource())))
                // /mzrl:poll reset：清空所有人的票 + 重新开放（第 235 项：与 end 同口径——OP／单机房主，或投票管理员）
                .then(Commands.literal("reset")
                        .requires(PollCommands::isAdminOrOp)
                        .executes(ctx -> {
                            int cleared = RolePollManager.reset(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.translatable(
                                    "commands.mozzarella.poll.reset", cleared), true);
                            return 1;
                        }))
                // /mzrl:poll end：结束本轮投票（投票管理员或 op）
                .then(Commands.literal("end")
                        .requires(PollCommands::isAdminOrOp)
                        .executes(ctx -> {
                            MinecraftServer server = ctx.getSource().getServer();
                            if (!RolePollManager.endPoll(server)) {
                                ctx.getSource().sendFailure(
                                        Component.translatable("commands.mozzarella.poll.end.already"));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.translatable(
                                    "commands.mozzarella.poll.end.done"), true);
                            return 1;
                        }))
                // /mzrl:poll admin：投票管理员名单（第 232 项：根不带执行体，列名单挪到 list）
                .then(Commands.literal("admin")
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    list(ctx);
                                    return 1;
                                }))
                        .then(Commands.literal("add")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> change(ctx, true, RolePollManager.AdminScope.SERVER, false))
                                        .then(Commands.literal("save")
                                                .executes(ctx -> change(ctx, true, RolePollManager.AdminScope.SAVE, false)))
                                        // 第 232 项新增：显式要服务器级，落不下去就报错（不像默认那样悄悄落到存档级）
                                        .then(Commands.literal("server")
                                                .executes(ctx -> change(ctx, true, RolePollManager.AdminScope.SERVER, true)))))
                        .then(Commands.literal("remove")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> change(ctx, false, RolePollManager.AdminScope.SERVER, false))
                                        .then(Commands.literal("save")
                                                .executes(ctx -> change(ctx, false, RolePollManager.AdminScope.SAVE, false)))
                                        .then(Commands.literal("server")
                                                .executes(ctx -> change(ctx, false, RolePollManager.AdminScope.SERVER, true)))))
                        .then(Commands.literal("clear")
                                .requires(source -> source.hasPermission(2))
                                // 第 232 项：不带后缀 = 清"所有"（服务器级 + 存档级）
                                .executes(PollCommands::clearAll)
                                .then(Commands.literal("save")
                                        .executes(ctx -> clear(ctx, RolePollManager.AdminScope.SAVE, false)))
                                .then(Commands.literal("server")
                                        .executes(ctx -> clear(ctx, RolePollManager.AdminScope.SERVER, true)))));
    }

    /** 打开投票界面（原根命令的行为，第 232 项挪到 {@code start}）。 */
    private static int open(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(
                    Component.translatable("commands.mozzarella.config.player_only"));
            return 0;
        }
        RolePollManager.open(player);
        return 1;
    }

    /** 结束／重置投票的权限：投票管理员本人，或 OP 2 级（第 235 项把 {@code reset} 也并进这个判据）。 */
    private static boolean isAdminOrOp(CommandSourceStack source) {
        if (source.hasPermission(2)) {
            return true;
        }
        ServerPlayer player = source.getPlayer();
        return player != null && RolePollManager.isVoteAdmin(source.getServer(), player.getUUID());
    }

    private static void list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        // 第 27 项：只回一份"当前生效"的名单（服务器级会自动落到存档级，分开列只会让人误会）
        List<UUID> effective = List.copyOf(RolePollManager.effectiveAdmins(server));
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.poll.admin.header")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSystemMessage(Component.translatable("commands.mozzarella.poll.admin.effective",
                effective.isEmpty() ? "—" : names(effective, server)).withStyle(ChatFormatting.GRAY));
        boolean ended = RolePollManager.isEnded();
        source.sendSystemMessage(Component.translatable(ended
                ? "commands.mozzarella.poll.admin.state_ended"
                : "commands.mozzarella.poll.admin.state_open").withStyle(ChatFormatting.GRAY));
    }

    private static String names(List<UUID> ids, MinecraftServer server) {
        StringBuilder sb = new StringBuilder();
        for (UUID id : ids) {
            if (sb.length() > 0) {
                sb.append("§7, §f");
            }
            sb.append(nameOf(id, server));
        }
        return sb.toString();
    }

    /** 优先取在线玩家名，其次取服务器缓存里的历史名字，再其次是投票记录里存的名字，最后才退化成 UUID。 */
    static String nameOf(UUID id, MinecraftServer server) {
        ServerPlayer online = server == null ? null : server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        if (server != null) {
            var cached = server.getProfileCache().get(id);
            if (cached.isPresent()) {
                return cached.get().getName();
            }
        }
        String stored = RolePollManager.nameOf(id);
        return stored == null ? id.toString() : stored;
    }

    /**
     * 改名单。
     *
     * @param strict 第 232 项新增：{@code true} = 显式要"服务器级"，当前形态下落不成服务器级就<b>直接失败</b>
     *               （不像默认分支那样悄悄落到存档级）；{@code false} = 沿用 {@code effectiveScope} 的兜底
     */
    private static int change(CommandContext<CommandSourceStack> ctx, boolean add,
            RolePollManager.AdminScope scope, boolean strict) {
        try {
            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
            MinecraftServer server = ctx.getSource().getServer();
            // 单机/局域网没有"服务器级"：请求服务器级时自动落到存档级（RolePollManager#effectiveScope）
            RolePollManager.AdminScope actual = RolePollManager.effectiveScope(server, scope);
            if (strict && actual != scope) {
                ctx.getSource().sendFailure(
                        Component.translatable("commands.mozzarella.poll.admin.scope_unavailable"));
                return 0;
            }
            boolean changed = RolePollManager.setAdmin(server, target.getUUID(), add, actual);
            String name = target.getGameProfile().getName();
            if (!changed) {
                ctx.getSource().sendFailure(Component.translatable(add
                        ? "commands.mozzarella.poll.admin.already"
                        : "commands.mozzarella.poll.admin.not_admin", name));
                return 0;
            }
            ctx.getSource().sendSuccess(() -> Component.translatable(add
                    ? "commands.mozzarella.poll.admin.added"
                    : "commands.mozzarella.poll.admin.removed",
                    name, Component.translatable(scopeKey(actual))), true);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            ctx.getSource().sendFailure(Component.translatable("commands.mozzarella.poll.admin.no_target"));
            return 0;
        }
    }

    /**
     * 清空<b>所有</b>名单（服务器级 + 存档级）。
     *
     * <p>第 232 项：原来的 {@code admin clear} 只清服务器级这一层，现在改成"全都清"，
     * 想只清一层用 {@code clear save} / {@code clear server}。</p>
     */
    private static int clearAll(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        int serverLevel = RolePollManager.clearAdmins(server, RolePollManager.AdminScope.SERVER);
        int saveLevel = RolePollManager.clearAdmins(server, RolePollManager.AdminScope.SAVE);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.poll.admin.cleared_all", serverLevel, saveLevel), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx, RolePollManager.AdminScope scope,
            boolean strict) {
        MinecraftServer server = ctx.getSource().getServer();
        RolePollManager.AdminScope actual = RolePollManager.effectiveScope(server, scope);
        if (strict && actual != scope) {
            ctx.getSource().sendFailure(
                    Component.translatable("commands.mozzarella.poll.admin.scope_unavailable"));
            return 0;
        }
        int n = RolePollManager.clearAdmins(server, actual);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.mozzarella.poll.admin.cleared",
                n, Component.translatable(scopeKey(actual))), true);
        return 1;
    }

    private static String scopeKey(RolePollManager.AdminScope scope) {
        return scope == RolePollManager.AdminScope.SERVER
                ? "commands.mozzarella.poll.admin.scope_server.short"
                : "commands.mozzarella.poll.admin.scope_save.short";
    }
}
