package com.mozzarella.command;

import com.mozzarella.VersionCheck;
import com.mozzarella.network.MozzarellaNewsPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.mojang.brigadier.CommandDispatcher;

/**
 * {@code /mzrl:news}——查看本版本的更新公告（用户 2026/9/30 新增的公告系统）。
 *
 * <p><b>命令不需要权限</b>（用户口径）：谁都能随时重看。正文在客户端 jar 里的
 * {@code assets/mozzarella/texts/update_logs.md}，服务端只发一条"请打开公告页"的包
 * （{@link MozzarellaNewsPayload}，{@code manual = true}）。</p>
 *
 * <p>同一套包也用在"版本更新后首次进入服务器"：玩家加入时发一条 {@code manual = false}，
 * 客户端自己判断这个（服务器 + 版本）见过没有——见过就静默忽略，没见过就弹一次并记下。</p>
 */
public final class NewsCommand {

    private NewsCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        dispatcher.register(Commands.literal(name)
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player == null) {
                        ctx.getSource().sendFailure(
                                Component.translatable("commands.mozzarella.news.player_only"));
                        return 0;
                    }
                    ServerPlayNetworking.send(player, new MozzarellaNewsPayload(true));
                    return 1;
                }));
    }

    /** 玩家加入时调用：请客户端按"见过没有"自己决定弹不弹。 */
    public static void offerOnJoin(ServerPlayer player) {
        if (player != null && VersionCheck.VERSION != null) {
            ServerPlayNetworking.send(player, new MozzarellaNewsPayload(false));
        }
    }
}
