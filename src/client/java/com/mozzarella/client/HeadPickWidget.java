package com.mozzarella.client;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

/**
 * 背包界面里的一颗头像，点它就把这个人定为某个技能的目标。
 *
 * <p>照宿主巫毒师的 {@code VoodooPlayerWidget} 写的——同一套 16×16 头像 + 道具槽底衬，
 * 玩家一眼就知道这是"选人"而不是别的什么。冷却灰度那部分没抄：我们这两处
 * （古怪神探选收款人、伪造家选假人的脸）都是<b>随时可改的预设</b>，不花钱也没冷却。</p>
 *
 * <p>选中态由外面传进来的 {@code selected} 判定——两处的"现在选中谁"都存在各自的
 * 客户端静态状态里，而那份状态由<b>服务端</b>的回执包维护，不是点一下就自己改的。</p>
 */
public class HeadPickWidget extends Button {

    private final UUID targetUuid;
    private final PlayerInfo targetInfo;
    private final Predicate<UUID> selected;
    private final Function<Boolean, Component> tooltip;

    /**
     * @param selected 判断某个 UUID 此刻是不是选中态
     * @param tooltip  鼠标悬停时显示什么（入参 = 此刻是不是选中态，用来区分"选他"与"取消"）
     * @param onPick   点下去干嘛（通常是发一个 C2S 提议包）
     */
    public HeadPickWidget(LimitedInventoryScreen screen, int x, int y, UUID targetUuid,
            PlayerInfo targetInfo, Predicate<UUID> selected, Function<Boolean, Component> tooltip,
            Consumer<UUID> onPick) {
        super(x, y, 16, 16, Component.empty(), b -> onPick.accept(targetUuid), DEFAULT_NARRATION);
        this.targetUuid = targetUuid;
        this.targetInfo = targetInfo;
        this.selected = selected;
        this.tooltip = tooltip;
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || targetInfo == null || client.font == null) {
            return;
        }
        var skin = targetInfo.getSkin();
        if (skin == null || skin.texture() == null) {
            return;
        }

        context.blitSprite(ShopEntry.Type.TOOL.getTexture(), getX() - 7, getY() - 7, 30, 30);
        PlayerFaceRenderer.draw(context, skin.texture(), getX(), getY(), 16);

        boolean on = selected.test(targetUuid);
        if (on) {
            highlight(context);
        }
        if (isHovered()) {
            highlight(context);
            Component tip = tooltip.apply(on);
            context.renderTooltip(client.font, tip, getX() - 4 - client.font.width(tip) / 2, getY() - 9);
        }
    }

    /** 和宿主商店槽一样的那层半透明白 —— 它那份 {@code drawShopSlotHighlight} 是 private，只好照抄。 */
    private void highlight(GuiGraphics context) {
        int color = -1862287543;
        context.fillGradient(RenderType.guiOverlay(), getX(), getY(), getX() + 16, getY() + 14, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), getX(), getY() + 14, getX() + 15, getY() + 15, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), getX(), getY() + 15, getX() + 14, getY() + 16, color, color, 0);
    }
}
