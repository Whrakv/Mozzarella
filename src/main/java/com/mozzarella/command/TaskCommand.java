package com.mozzarella.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.mozzarella.minigame.PaintingQuest;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /mzrl:task painting [&lt;玩家&gt;]}——<b>调试用</b>的"发一条绘画任务"（第 207 项，用户 10/1）。
 *
 * <p>绘画任务现在是一条**平民任务**（宿主 {@code SREPlayerTaskComponent} 的 {@code Task.CUSTOM} 槽，
 * 与"喝饮料 / 吃零食"并列），派发者是玩家自己（右键画板即接）。这条命令只是把同一件事
 * 提前做掉，用于验证"接任务 → 画满 → 结算"这条链路。</p>
 *
 * <p>需要 OP（{@code /mzrl:weight} 那种只读命令不要权限，这条会改人状态）。</p>
 *
 * <p>第 220 项（用户 10/1）：原来职业名走的是 {@code StringArgumentType.word()}，
 * 而 brigadier 的 {@code SINGLE_WORD} 用的是 {@code readUnquotedString()}，
 * 允许的字符只有 {@code 0-9 A-Z a-z _ - . +}——<b>冒号不在内</b>，
 * 所以 {@code mozzarella:painting} 会在 {@code mozzarella} 处截断并抛
 * {@code Expected whitespace to end one argument, but found trailing data}，
 * 命令彻底不可用。
 * 现在把<b>完整 id</b>（{@code mozzarella:painting}）注册成字面量分支（字面量逐字比较、支持冒号，
 * 根节点 {@code mzrl:task} 就是这么工作的）。</p>
 *
 * <p>第 235 项（用户 10/1）：<b>只认完整 id</b>——原来还额外接受裸名 {@code painting}，
 * 但半名容易和别的命名空间撞车（将来别的模组也可能有 {@code painting}），所以去掉。</p>
 */
public final class TaskCommand {

    private TaskCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        dispatcher.register(Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal(PaintingQuest.ID)
                        .executes(ctx -> grant(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> grant(ctx, EntityArgument.getPlayer(ctx, "player")))))
                // 兜底：别的种类给一句人话提示（而不是 brigadier 的原始报错）
                .then(Commands.argument("kind", StringArgumentType.word())
                        .executes(ctx -> {
                            String kind = StringArgumentType.getString(ctx, "kind");
                            ctx.getSource().sendFailure(Component.translatable(
                                    "commands.mozzarella.task.unknown_kind", kind,
                                    PaintingQuest.ID));
                            return 0;
                        })));
    }

    /** 走的就是右键画板那条路（{@code PaintingQuest#grantTask}）。 */
    private static int grant(CommandContext<CommandSourceStack> ctx, ServerPlayer target)
            throws CommandSyntaxException {
        if (!PaintingQuest.grantTask(target)) {
            ctx.getSource().sendFailure(Component.translatable("commands.mozzarella.task.slot_taken",
                    target.getGameProfile().getName()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.task.granted", target.getGameProfile().getName(), PaintingQuest.ID), false);
        return 1;
    }
}
