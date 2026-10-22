package com.mozzarella.client;

import java.awt.Point;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.client.gui.screen.ingame.RoleScreenHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import org.agmas.noellesroles.client.rolescreen.PlayerListRoleScreenExtension;

/**
 * 命运少女的背包界面扩展：一排头像，事先挑好【你有我有】的转账对象。
 *
 * <p>走的是宿主现成的那条路——{@code SRERole.setInventoryScreenExtensionFactory} +
 * {@link PlayerListRoleScreenExtension}（古怪神探的【慷慨解囊】、巫毒师、伪装者都在用），
 * 分页、搜索框、按名排序全是白捡的，我们只提供"列谁"和"点了之后干嘛"。</p>
 *
 * <p>列表<b>只摆服务端下发的可转账名单里的头像</b>——那就是"在线的杀手阵营玩家、不含她自己"，
 * 其余玩家连头像都不显示。名单随 {@link com.mozzarella.network.HaiqingTransferStatePayload} 下发，
 * 客户端不自己判阵营（拿不到全貌）；服务端仍在收包与自动转账时二次校验，名单为空时界面照常打开。</p>
 */
public final class HaiqingTransferScreenExtension extends PlayerListRoleScreenExtension<UUID> {

    @Override
    protected RoleScreenHelper<UUID> createHelper(LocalPlayer player) {
        RoleScreenHelper<UUID> helper = new RoleScreenHelper<>(
                player,
                com.mozzarella.MozzarellaMod.haiqingRole(),
                this::createWidget,
                TEXT_PROVIDER,
                this::drawProgress,
                this::eligiblePlayers);
        helper.setNameExtractor(this::nameOf);
        return helper;
    }

    private String nameOf(UUID uuid) {
        PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(uuid);
        return info == null ? "" : info.getProfile().getName();
    }

    private Button createWidget(LimitedInventoryScreen screen, int x, int y, UUID uuid, int index) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return null;
        }
        PlayerInfo info = client.player.connection.getPlayerInfo(uuid);
        if (info == null) {
            return null;
        }
        HeadPickWidget widget = new HeadPickWidget(screen, x, y, uuid, info,
                HaiqingTransferState::isTarget,
                on -> on
                        ? Component.translatable("widget.mozzarella.haiqing.transfer_deselect",
                                info.getProfile().getName())
                        : Component.translatable("widget.mozzarella.haiqing.transfer_select",
                                info.getProfile().getName(), HaiqingTransferState.amount()),
                target -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                        .send(new com.mozzarella.network.HaiqingTransferPayload(target)));
        screen.addRoleWidget(widget);
        return widget;
    }

    /**
     * 列表下方那两行：转给谁、补发【命运的指引】攒到哪儿了。
     *
     * <p>没人可转（名单为空）时第一行换成一句提示，界面依旧照常打开——此时头像区是空的，
     * 不给提示会让人以为界面坏了。</p>
     */
    private void drawProgress(GuiGraphics context, Point center) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.font == null) {
            return;
        }
        UUID target = HaiqingTransferState.target();
        Component line;
        if (target == null && HaiqingTransferState.hasNoEligible()) {
            line = Component.translatable("hud.mozzarella.haiqing.transfer_none_eligible");
        } else if (target == null) {
            line = Component.translatable("hud.mozzarella.haiqing.transfer_none", HaiqingTransferState.amount());
        } else {
            line = Component.translatable("hud.mozzarella.haiqing.transfer_to",
                    nameOf(target), HaiqingTransferState.amount());
        }
        Component progress = Component.translatable("hud.mozzarella.haiqing.transfer_progress",
                HaiqingTransferState.transferred(), HaiqingTransferState.threshold());

        context.drawString(client.font, line,
                center.x - client.font.width(line) / 2, center.y + 40, 0xFFA0CBF5);
        context.drawString(client.font, progress,
                center.x - client.font.width(progress) / 2, center.y + 52, 0xFFA0CBF5);
    }

    /**
     * 头像候选名单：<b>只摆服务端下发的可转账名单里的玩家</b>（{@link HaiqingTransferState#isEligible}），
     * 也就是"在线的杀手阵营玩家、不含她自己"。
     *
     * <p>为什么不在这里自己算阵营：阵营映射是服务端算的，客户端拿不到全量信息（{@code isKillerTeam}
     * 只有服务端一侧有全貌），硬在客户端猜会漏人或多列。名单由服务端随状态包下发；这里的
     * "存活 / 非旁观"过滤只是名单过期（最多 20 tick）时的兜底，服务端仍在收包与自动转账时二次校验。
     * 名单为空时返回空表——界面照常打开，由 {@link #drawProgress} 给一句提示。</p>
     */
    private List<UUID> eligiblePlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return List.of();
        }
        return client.player.connection.getOnlinePlayerIds().stream()
                .filter(uuid -> !uuid.equals(client.player.getUUID()))
                .filter(HaiqingTransferState::isEligible)
                .filter(uuid -> client.player.connection.getPlayerInfo(uuid) != null)
                .filter(uuid -> {
                    // 名单最多过期 20 tick：这中间死了的人不该再摆出来
                    var entity = client.level.getPlayerByUUID(uuid);
                    return entity != null && !entity.isSpectator();
                })
                .collect(Collectors.toList());
    }
}
