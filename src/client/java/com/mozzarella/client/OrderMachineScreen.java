package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.network.OrderMachineEntriesPayload;
import com.mozzarella.network.SubmitOrderPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 【订单机】订货界面：服务端把折好的报价单推过来，这里画成按钮列表。
 *
 * <p>每条 = 商品图标 + 名字 + 折后价；点一下就 {@link SubmitOrderPayload} 把序号发回去并关窗。
 * 条目多时滚轮翻页（每屏 3 列 × 7 行）。</p>
 */
public class OrderMachineScreen extends Screen {

    private static final int PANEL_WIDTH = 330;
    private static final int COLS = 3;
    private static final int ROWS = 7;
    private static final int CELL_W = 100;
    private static final int CELL_H = 24;

    private final List<OrderMachineEntriesPayload.Entry> offers;
    private int scrollOffset;

    public OrderMachineScreen(OrderMachineEntriesPayload payload) {
        super(Component.translatable("screen.mozzarella.order_machine"));
        this.offers = new ArrayList<>(payload.entries());
    }

    /** Bug 修复 3：收到新报价（职业互换后服务端重推）→ 原地刷新列表。 */
    public void update(OrderMachineEntriesPayload payload) {
        this.offers.clear();
        this.offers.addAll(payload.entries());
        this.scrollOffset = 0;
        rebuild();
    }

    private int panelX() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        return (height - (ROWS * CELL_H + 40)) / 2;
    }

    private int maxScroll() {
        int rows = (offers.size() + COLS - 1) / COLS;
        return Math.max(0, rows - ROWS);
    }

    @Override
    protected void init() {
        super.init();
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        int left = panelX() + 8;
        int top = panelTop() + 30;
        int visible = COLS * ROWS;
        for (int i = scrollOffset * COLS; i < offers.size() && i < scrollOffset * COLS + visible; i++) {
            OrderMachineEntriesPayload.Entry entry = offers.get(i);
            int idx = i;
            int row = (i - scrollOffset * COLS) / COLS;
            int col = (i - scrollOffset * COLS) % COLS;
            // Bug 修复 1：食物/饮品条目显示「食物」「饮品」，不再显示苹果/香槟的英文物品名
            Component label = entryLabel(entry)
                    .copy()
                    .append(Component.literal("  " + entry.price())
                            .withStyle(ChatFormatting.GOLD));
            addRenderableWidget(Button.builder(label, b -> submit(idx))
                    .bounds(left + col * (CELL_W + 4), top + row * (CELL_H + 3), CELL_W, CELL_H)
                    .build());
        }
    }

    private void submit(int index) {
        ClientPlayNetworking.send(new SubmitOrderPayload(index));
        onClose();
    }

    /** Bug 修复 1：食物/饮品条目显示「食物」「饮品」（与订单 HUD 同一套键）。 */
    private static Component entryLabel(OrderMachineEntriesPayload.Entry entry) {
        return switch (entry.kind()) {
            case 1 -> net.minecraft.network.chat.Component.translatable("item.mozzarella.meituan.food");
            case 2 -> net.minecraft.network.chat.Component.translatable("item.mozzarella.meituan.drink");
            default -> Component.literal(entry.icon().getHoverName().getString());
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY < 0 && scrollOffset < maxScroll()) {
            scrollOffset++;
            rebuild();
        } else if (scrollY > 0 && scrollOffset > 0) {
            scrollOffset--;
            rebuild();
        }
        return true;
    }

    /** 底板画在控件底下（照 FannyChoiceScreen 的约定）。 */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int left = panelX();
        int top = panelTop();
        int rows = Math.min(ROWS, (offers.size() + COLS - 1) / COLS);
        g.fill(left, top, left + PANEL_WIDTH, top + rows * CELL_H + 50, 0xEE1A1A0E);
        g.fill(left + 3, top + 3, left + PANEL_WIDTH - 3, top + rows * CELL_H + 47, 0xCC2E2A14);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int cx = panelX() + PANEL_WIDTH / 2;
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                cx, panelTop() + 12, 0xFFFFFF);
        if (offers.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.mozzarella.order_machine.empty")
                    .withStyle(ChatFormatting.GRAY), cx, panelTop() + 60, 0xFFFFFF);
        }
        // 商品图标盖在按钮文字左边
        int left = panelX() + 8;
        int top = panelTop() + 30;
        int visible = COLS * ROWS;
        for (int i = scrollOffset * COLS; i < offers.size() && i < scrollOffset * COLS + visible; i++) {
            int row = (i - scrollOffset * COLS) / COLS;
            int col = (i - scrollOffset * COLS) % COLS;
            ItemStack icon = offers.get(i).icon();
            g.renderItem(icon, left + col * (CELL_W + 4) + 2, top + row * (CELL_H + 3) + 4);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
