package com.mozzarella.client;

import com.mozzarella.network.MapPoolSavePayload;
import com.mozzarella.network.OpenMapPoolPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 随机地图池勾选界面（{@code /mzrl:mappool}）：点一行切换勾选，关掉界面（Esc 或「完成」）即把结果发回服务端。
 */
public class RandomMapPoolScreen extends Screen {

    private static final int PANEL_W = 340;
    private static final int ROW_H = 20;
    private static final int HEADER_H = 46;
    private static final int FOOTER_H = 34;

    private final List<OpenMapPoolPayload.Entry> entries;
    private final boolean[] checked;
    private float scroll;
    private boolean sent;

    public RandomMapPoolScreen(OpenMapPoolPayload payload) {
        super(Component.translatable("screen.mozzarella.mappool.title"));
        this.entries = payload.entries();
        this.checked = new boolean[entries.size()];
        for (int i = 0; i < checked.length; i++) {
            checked[i] = entries.get(i).included();
        }
    }

    private int panelH() {
        return Math.min(height - 20, HEADER_H + FOOTER_H + Math.max(3, entries.size()) * ROW_H + 8);
    }

    private int left() {
        return (width - PANEL_W) / 2;
    }

    private int top() {
        return (height - panelH()) / 2;
    }

    private int listTop() {
        return top() + HEADER_H;
    }

    private int listBottom() {
        return top() + panelH() - FOOTER_H;
    }

    private int maxScroll() {
        return Math.max(0, entries.size() * ROW_H - (listBottom() - listTop()));
    }

    @Override
    protected void init() {
        super.init();
        int bw = 100;
        int y = top() + panelH() - FOOTER_H + 8;
        int x = left() + (PANEL_W - bw * 3 - 8) / 2;
        addRenderableWidget(Button.builder(Component.translatable("screen.mozzarella.mappool.all"), b -> setAll(true))
                .bounds(x, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.mozzarella.mappool.none"), b -> setAll(false))
                .bounds(x + bw + 4, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.mozzarella.mappool.done"), b -> onClose())
                .bounds(x + (bw + 4) * 2, y, bw, 20).build());
        scroll = Math.min(scroll, maxScroll());
    }

    private void setAll(boolean value) {
        java.util.Arrays.fill(checked, value);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= left() + 6 && mouseX < left() + PANEL_W - 6
                && mouseY >= listTop() && mouseY < listBottom()) {
            int index = (int) ((mouseY - listTop() + scroll) / ROW_H);
            if (index >= 0 && index < entries.size()) {
                checked[index] = !checked[index];
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (float) scrollY * ROW_H));
        return true;
    }

    /** 底板画在控件底下（{@code Screen#render} 第一句就是 renderBackground）。 */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int l = left();
        int t = top();
        g.fill(l, t, l + PANEL_W, t + panelH(), 0xEE101418);
        g.fill(l + 3, t + 3, l + PANEL_W - 3, t + panelH() - 3, 0xCC1C2630);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int l = left();
        int t = top();
        int cx = l + PANEL_W / 2;
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), cx, t + 8, 0xFFFFFF);
        int count = 0;
        for (boolean b : checked) {
            if (b) {
                count++;
            }
        }
        g.drawCenteredString(font, Component.translatable("screen.mozzarella.mappool.hint").withStyle(ChatFormatting.GRAY),
                cx, t + 20, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.mozzarella.mappool.count", count, entries.size())
                        .withStyle(count == 0 ? ChatFormatting.YELLOW : ChatFormatting.WHITE),
                cx, t + 32, 0xFFFFFF);

        int top = listTop();
        int bottom = listBottom();
        if (entries.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.mozzarella.mappool.empty")
                    .withStyle(ChatFormatting.GRAY), cx, top + 10, 0xFFFFFF);
            return;
        }
        g.enableScissor(l + 4, top, l + PANEL_W - 4, bottom);
        for (int i = 0; i < entries.size(); i++) {
            int y = top - (int) scroll + i * ROW_H;
            if (y + ROW_H < top || y > bottom) {
                continue;
            }
            OpenMapPoolPayload.Entry e = entries.get(i);
            boolean hover = mouseX >= l + 6 && mouseX < l + PANEL_W - 6 && mouseY >= Math.max(y, top)
                    && mouseY < Math.min(y + ROW_H, bottom);
            if (hover) {
                g.fill(l + 6, y, l + PANEL_W - 6, y + ROW_H - 1, 0x33FFFFFF);
            }
            // 勾选框
            int bx = l + 12;
            int by = y + (ROW_H - 10) / 2;
            g.fill(bx, by, bx + 10, by + 10, 0xFF8A9AA8);
            g.fill(bx + 1, by + 1, bx + 9, by + 9, 0xFF101418);
            if (checked[i]) {
                g.fill(bx + 2, by + 2, bx + 8, by + 8, 0xFF55DD77);
            }
            g.drawString(font, label(e, checked[i]), bx + 16, y + 6, 0xFFFFFF);
        }
        g.disableScissor();
        // 滚动条
        int total = entries.size() * ROW_H;
        int view = bottom - top;
        if (total > view) {
            int barH = Math.max(12, view * view / total);
            int barY = top + (int) ((view - barH) * (scroll / maxScroll()));
            g.fill(l + PANEL_W - 8, barY, l + PANEL_W - 5, barY + barH, 0xAAFFFFFF);
        }
    }

    private Component label(OpenMapPoolPayload.Entry e, boolean on) {
        MutableComponent name = e.display().isEmpty()
                ? Component.literal(e.id())
                : Component.translatable(e.display()).append(Component.literal(" (" + e.id() + ")")
                        .withStyle(ChatFormatting.DARK_GRAY));
        name.withStyle(on ? ChatFormatting.WHITE : ChatFormatting.GRAY);
        Component note = hostNote(e);
        if (note != null) {
            name.append(Component.literal("  ")).append(note);
        }
        return name;
    }

    private static Component hostNote(OpenMapPoolPayload.Entry e) {
        String key;
        Object[] args = new Object[0];
        if (e.hostReason() == OpenMapPoolPayload.HOST_NOT_IN_CONFIG) {
            key = "screen.mozzarella.mappool.host_not_in_config";
        } else if (e.hostReason() == OpenMapPoolPayload.HOST_DISABLED) {
            key = "screen.mozzarella.mappool.host_disabled";
        } else if (e.minCount() >= 0 || e.maxCount() >= 0) {
            key = "screen.mozzarella.mappool.host_players";
            args = new Object[] {e.minCount() >= 0 ? e.minCount() : "-", e.maxCount() >= 0 ? e.maxCount() : "-"};
        } else {
            return null;
        }
        return I18n.exists(key)
                ? Component.translatable(key, args).withStyle(ChatFormatting.GOLD)
                : null;
    }

    @Override
    public void removed() {
        super.removed();
        if (sent) {
            return;
        }
        sent = true;
        List<String> excluded = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            if (!checked[i]) {
                excluded.add(entries.get(i).id());
            }
        }
        if (ClientPlayNetworking.canSend(MapPoolSavePayload.TYPE)) {
            ClientPlayNetworking.send(new MapPoolSavePayload(excluded));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
