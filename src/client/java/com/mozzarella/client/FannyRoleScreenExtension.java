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
 * 古怪神探的背包界面扩展：一排头像，事先挑好【慷慨解囊】的收款人。
 *
 * <p>走的是宿主现成的那条路——{@code SRERole.setInventoryScreenExtensionFactory} +
 * {@link PlayerListRoleScreenExtension}（巫毒师、静语者、伪装者都在用），
 * 分页、搜索框、按名排序全是白捡的，我们只提供"列谁"和"点了之后干嘛"。</p>
 *
 * <p>列表<b>只列活人</b>：死人收不到钱，摆在那儿只会让人点空。</p>
 */
public final class FannyRoleScreenExtension extends PlayerListRoleScreenExtension<UUID> {

    @Override
    protected RoleScreenHelper<UUID> createHelper(LocalPlayer player) {
        RoleScreenHelper<UUID> helper = new RoleScreenHelper<>(
                player,
                com.mozzarella.MozzarellaMod.fannyRole(),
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
                FannyDonateState::isTarget,
                on -> on
                        ? Component.translatable("widget.mozzarella.fanny.deselect",
                                info.getProfile().getName())
                        : Component.translatable("widget.mozzarella.fanny.select",
                                info.getProfile().getName(), FannyDonateState.amount()),
                target -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                        .send(new com.mozzarella.network.FannyDonatePayload(target)));
        screen.addRoleWidget(widget);
        return widget;
    }

    /** 列表下方那一行：转多少、给谁、觉醒攒到哪儿了。 */
    private void drawProgress(GuiGraphics context, Point center) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.font == null) {
            return;
        }
        UUID target = FannyDonateState.target();
        Component line = target == null
                ? Component.translatable("hud.mozzarella.fanny.donate_none", FannyDonateState.amount())
                : Component.translatable("hud.mozzarella.fanny.donate_to",
                        nameOf(target), FannyDonateState.amount());
        Component progress = FannyDonateState.awakened()
                ? Component.translatable("hud.mozzarella.fanny.donate_awakened")
                : Component.translatable("hud.mozzarella.fanny.donate_progress",
                        FannyDonateState.donated(), FannyDonateState.threshold());

        context.drawString(client.font, line,
                center.x - client.font.width(line) / 2, center.y + 40, 0xFFFF99);
        context.drawString(client.font, progress,
                center.x - client.font.width(progress) / 2, center.y + 52, 0xFFFF99);
    }

    private List<UUID> eligiblePlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return List.of();
        }
        return client.player.connection.getOnlinePlayerIds().stream()
                .filter(uuid -> !uuid.equals(client.player.getUUID()))
                .filter(uuid -> client.player.connection.getPlayerInfo(uuid) != null)
                .filter(uuid -> {
                    // 只列活人：死人收不到钱。旁观者查不到实体，一并滤掉。
                    var entity = client.level.getPlayerByUUID(uuid);
                    return entity != null && !entity.isSpectator();
                })
                .collect(Collectors.toList());
    }
}
