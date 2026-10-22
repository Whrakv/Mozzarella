package com.mozzarella.client;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;

/**
 * 【千里眼·凝视】的选人界面：从当前计入千里眼的人里挑一个，切到他的第三人称视角。
 *
 * <p>名单直接取自 {@link CocoGazeHud#currentWatchers()}——千里眼判定本就在客户端本地做，
 * 服务端不掌握这份名单，也就不必为此再走一次网络。</p>
 */
public class CocoGazeSelectScreen extends Screen {

    private static final int HEAD_SIZE = 24;

    private final List<CocoGazeHud.Watcher> watchers;

    public CocoGazeSelectScreen(List<CocoGazeHud.Watcher> watchers) {
        super(Component.translatable("screen.mozzarella.coco.gaze_title"));
        this.watchers = watchers;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        if (watchers.isEmpty()) {
            return;
        }
        int cols = Math.min(6, watchers.size());
        int bw = 64;
        int bh = HEAD_SIZE + 18;
        int sx = 6;
        int sy = 6;
        int rows = (int) Math.ceil(watchers.size() / (double) cols);
        int startX = (width - (cols * (bw + sx) - sx)) / 2;
        int startY = (height - (rows * (bh + sy) - sy)) / 2;
        for (int i = 0; i < watchers.size(); i++) {
            CocoGazeHud.Watcher w = watchers.get(i);
            int x = startX + (i % cols) * (bw + sx);
            int y = startY + (i / cols) * (bh + sy);
            addRenderableWidget(new WatcherButton(x, y, bw, bh, w));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // super.render 内部已经画过背景了，别重复调，否则模糊/压暗叠两层
        super.render(g, mouseX, mouseY, delta);
        Component title = Component.translatable(
                watchers.isEmpty() ? "screen.mozzarella.coco.gaze_empty" : "screen.mozzarella.coco.gaze_title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        g.drawCenteredString(font, title, width / 2, 24, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 一名可凝视的观众：头像 + 名字 + 距离。 */
    private class WatcherButton extends Button {

        private final CocoGazeHud.Watcher watcher;

        WatcherButton(int x, int y, int w, int h, CocoGazeHud.Watcher watcher) {
            super(x, y, w, h, Component.literal(watcher.name()), b -> {
            }, DEFAULT_NARRATION);
            this.watcher = watcher;
        }

        @Override
        public void onPress() {
            CocoGazeCamera.gazeAt(watcher.player());
            onClose();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hover = isHovered();
            g.fill(getX(), getY(), getX() + width, getY() + height, hover ? 0xC0603010 : 0x90101018);
            g.renderOutline(getX(), getY(), width, height, hover ? 0xFFFF9A4A : 0xFF5A4030);

            AbstractClientPlayer p = watcher.player();
            int headX = getX() + (width - HEAD_SIZE) / 2;
            int headY = getY() + 3;
            PlayerFaceRenderer.draw(g, p.getSkin().texture(), headX, headY, HEAD_SIZE);

            String name = watcher.name();
            String shown = font.width(name) <= width - 4 ? name : font.plainSubstrByWidth(name, width - 10) + "…";
            g.drawCenteredString(font, shown, getX() + width / 2,
                    headY + HEAD_SIZE + 3, hover ? 0xFFFFFF : 0xC8C8C8);
        }
    }
}
