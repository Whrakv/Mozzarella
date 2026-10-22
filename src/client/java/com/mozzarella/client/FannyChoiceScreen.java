package com.mozzarella.client;

import com.mozzarella.network.FannyChoicePayload;
import com.mozzarella.network.OpenFannyChoicePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 觉醒后的【麻烦制造者】二选一窗口：服务端抽好两个事件推过来，玩家挑一个。
 *
 * <p>技能的冷却在弹窗那一刻就已经烧掉了，所以这个窗口<b>按 Esc 关不掉</b>；
 * 真拖到超时，服务端会替他掷一个（{@code fannyChoiceTimeoutSeconds}）。</p>
 */
public class FannyChoiceScreen extends Screen {

    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 120;

    private final Component optionA;
    private final Component optionB;
    private int ticksLeft;
    private boolean sent;

    public FannyChoiceScreen(OpenFannyChoicePayload payload) {
        super(Component.translatable("screen.mozzarella.fanny.choice"));
        this.optionA = Component.translatable(payload.keyA());
        this.optionB = Component.translatable(payload.keyB());
        this.ticksLeft = Math.max(1, payload.seconds()) * 20;
    }

    private int panelX() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelY() {
        return (height - PANEL_HEIGHT) / 2;
    }

    @Override
    protected void init() {
        super.init();
        int left = panelX();
        int top = panelY();
        int bw = 130;
        addRenderableWidget(Button.builder(optionA, b -> send(0))
                .bounds(left + 10, top + 62, bw, 24).build());
        addRenderableWidget(Button.builder(optionB, b -> send(1))
                .bounds(left + PANEL_WIDTH - bw - 10, top + 62, bw, 24).build());
    }

    private void send(int index) {
        if (sent) {
            return;
        }
        sent = true;
        ClientPlayNetworking.send(new FannyChoicePayload(index));
        onClose();
    }

    @Override
    public void tick() {
        super.tick();
        if (--ticksLeft <= 0 && !sent) {
            // 超时由服务端兜底掷骰子，这里只是把窗口收掉。
            sent = true;
            onClose();
        }
    }

    /**
     * 底板要画在<b>控件底下</b>。{@code Screen#render} 的第一句就是
     * {@code renderBackground}，之后才轮到控件——所以底板只能挂在这儿画；
     * 挪到 {@code render} 里会把两个按钮糊掉。
     */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int left = panelX();
        int top = panelY();
        g.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xEE1A1A0E);
        g.fill(left + 3, top + 3, left + PANEL_WIDTH - 3, top + PANEL_HEIGHT - 3, 0xCC2E2A14);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);

        int top = panelY();
        int cx = panelX() + PANEL_WIDTH / 2;
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                cx, top + 14, 0xFFFFFF);
        g.drawCenteredString(font,
                Component.translatable("screen.mozzarella.fanny.choice_hint", Math.max(0, ticksLeft / 20))
                        .withStyle(ChatFormatting.GRAY),
                cx, top + 34, 0xFFFFFF);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
