package com.mozzarella.client;

import java.util.List;

import com.mozzarella.network.MeituanOrderDecisionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 外卖员的【接单机】窗口（第 136 项）：手持【接单机】右键打开，一屏看完
 * <b>待接取</b>（可以逐笔接单 / 拒单）与<b>已接取</b>（只读，含剩余时间）两类订单。
 *
 * <p>数据来源两条：待接取 = {@link MeituanOrderBoardClientState}（服务端在右键时推下来，
 * 之后每次增删改顺手重推）；已接取 = {@link MeituanClientState}（既有那套订单快照，HUD 同源）。</p>
 *
 * <p>接单/拒单只发 {@link MeituanOrderDecisionPayload}（带顾客 UUID，服务端按标识认账），
 * 成败由服务端说了算；关窗由服务端下一次推送或玩家自己按 Esc 完成。</p>
 */
public class MeituanOrderBoardScreen extends Screen {

    private static final int ROW_H = 14;
    private static final int BTN_W = 40;
    private static final int BTN_H = 12;

    public MeituanOrderBoardScreen() {
        super(Component.translatable("screen.mozzarella.meituan.order_board"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = top() + 14;
        // 第 185 项（用户 10/1）：按钮原先钉在 cx+150，两个 40 宽加间距要到 cx+234，
        // 而黄色底板的右边界是 cx+190 —— 于是按钮有一截露在面板外。改成从面板右边界往里排。
        int bx = panelRight() - 8 - BTN_W * 2 - 4;
        for (MeituanOrderBoardClientState.PendingOrder order : MeituanOrderBoardClientState.pending()) {
            addRenderableWidget(Button.builder(Component.translatable("gui.mozzarella.meituan.accept"),
                    b -> decide(order, true))
                    .bounds(bx, y - 2, BTN_W, BTN_H).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.mozzarella.meituan.reject"),
                    b -> decide(order, false))
                    .bounds(bx + BTN_W + 4, y - 2, BTN_W, BTN_H).build());
            y += ROW_H;
        }
    }

    /** 一屏的起点：固定在屏幕上方 1/4 处，列表向下长。 */
    private int top() {
        return Math.max(20, this.height / 4 - 20);
    }

    /** 第 165 项：底板与订单机同一套（左边界）。 */
    private int panelLeft() {
        return this.width / 2 - 190;
    }

    private int panelRight() {
        return this.width / 2 + 190;
    }

    /**
     * 第 165 项（用户 9/30 口径）：接单机的 UI 表现与订单机尽可能一致——
     * 照 {@code OrderMachineScreen} 那两块底色画一块深色面板，标题也用同一套"黄色 + 粗体"。
     */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int left = panelLeft();
        int right = panelRight();
        int top = top() - 26;
        int bottom = activeTop() + 6 + Math.max(1, MeituanClientState.orders().size()) * ROW_H + 8;
        g.fill(left, top, right, bottom, 0xEE1A1A0E);
        g.fill(left + 3, top + 3, right - 3, bottom - 3, 0xCC2E2A14);
    }

    /** "已接取"那一段的表头上沿（底板下边界按它算）。 */
    private int activeTop() {
        int rowY = top() + 14 + Math.max(1, MeituanOrderBoardClientState.pending().size()) * ROW_H + 6;
        return rowY + 14;
    }

    private void decide(MeituanOrderBoardClientState.PendingOrder order, boolean accept) {
        ClientPlayNetworking.send(new MeituanOrderDecisionPayload(order.customer(), accept));
        // 不关窗：服务端处理完会重推一份新的待接取列表（可能还有别的单），窗口就地刷新
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.5 起 Screen#render 第一句就是 renderBackground，自绘必须放在 super 之后
        super.render(graphics, mouseX, mouseY, partialTick);
        int cx = this.width / 2;
        int y = top();
        // 第 165 项：与订单机同款标题（黄色 + 粗体，居中）
        graphics.drawCenteredString(this.font,
                this.title.copy().withStyle(net.minecraft.ChatFormatting.YELLOW,
                        net.minecraft.ChatFormatting.BOLD),
                cx, y - 20, 0xFFFFFF);

        List<MeituanOrderBoardClientState.PendingOrder> pending =
                MeituanOrderBoardClientState.pending();
        graphics.drawString(this.font,
                Component.translatable("screen.mozzarella.meituan.pending_header", pending.size()),
                cx - 180, y, 0xFFFFD27F);
        int rowY = y + 14;
        if (pending.isEmpty()) {
            graphics.drawString(this.font,
                    Component.translatable("screen.mozzarella.meituan.pending_empty"),
                    cx - 172, rowY, 0xFF808080);
            rowY += ROW_H;
        } else {
            for (MeituanOrderBoardClientState.PendingOrder order : pending) {
                graphics.drawString(this.font, pendingLine(order), cx - 172, rowY, 0xFFFFFFFF);
                rowY += ROW_H;
            }
        }

        rowY += 6;
        List<MeituanClientState.ClientOrder> active = MeituanClientState.orders();
        graphics.drawString(this.font,
                Component.translatable("screen.mozzarella.meituan.active_header", active.size()),
                cx - 180, rowY, 0xFFFFD27F);
        rowY += 14;
        if (active.isEmpty()) {
            graphics.drawString(this.font,
                    Component.translatable("screen.mozzarella.meituan.active_empty"),
                    cx - 172, rowY, 0xFF808080);
        } else {
            long elapsed = (clientLevelGameTime() - MeituanClientState.receivedAtGameTime()) / 20;
            for (MeituanClientState.ClientOrder order : active) {
                graphics.drawString(this.font, activeLine(order, elapsed), cx - 172, rowY, 0xFFFFFFFF);
                rowY += ROW_H;
            }
        }
    }

    private long clientLevelGameTime() {
        return net.minecraft.client.Minecraft.getInstance().level == null ? 0L
                : net.minecraft.client.Minecraft.getInstance().level.getGameTime();
    }

    /**
     * 待接取一行：与右侧 HUD 订单列表**同一套写法**（第 184 项，用户 10/1）——
     * 顾客 · 货物 · 价格 · 剩余，其中价格用黄色、剩余秒数按紧急度变色（≤10 秒转红）。
     */
    private Component pendingLine(MeituanOrderBoardClientState.PendingOrder order) {
        Component customer = order.name() == null || order.name().isEmpty()
                ? Component.translatable("hud.mozzarella.meituan.anonymous_customer")
                        .withStyle(net.minecraft.ChatFormatting.GRAY)
                : Component.literal(order.name());
        int remaining = MeituanOrderBoardClientState.remainingSeconds(order);
        return Component.translatable("screen.mozzarella.meituan.pending_line", customer,
                ClientText.label(order.displayKey(), order.displayName()),
                Component.literal(String.valueOf(order.price()))
                        .withStyle(net.minecraft.ChatFormatting.YELLOW),
                timeComponent(remaining));
    }

    /**
     * 已接取一行：**照抄右侧 HUD 那一行**（顾客 · 货物 · 状态 · 剩余），
     * 连翻译键都用同一个，于是接单机里看到的与屏幕上右下角看到的完全一致（第 184 项）。
     */
    private Component activeLine(MeituanClientState.ClientOrder order, long elapsed) {
        Component customer = order.name() == null || order.name().isEmpty()
                ? Component.translatable("hud.mozzarella.meituan.anonymous_customer")
                        .withStyle(net.minecraft.ChatFormatting.GRAY)
                : Component.literal(order.name());
        Component goods;
        if (order.goodsHidden()) {
            goods = Component.translatable("hud.mozzarella.meituan.unknown_goods");
        } else if (order.goods().isEmpty()) {
            goods = switch (order.kind()) {
                case 1 -> Component.translatable("item.mozzarella.meituan.food");
                case 2 -> Component.translatable("item.mozzarella.meituan.drink");
                default -> Component.translatable("screen.mozzarella.meituan.goods_unknown");
            };
        } else {
            goods = order.goods().getHoverName();
        }
        Component status = order.hasGoods()
                ? Component.translatable("hud.mozzarella.meituan.ready")
                        .withStyle(net.minecraft.ChatFormatting.GREEN)
                : Component.translatable("hud.mozzarella.meituan.awaiting_pickup")
                        .withStyle(net.minecraft.ChatFormatting.GRAY);
        int remaining = (int) Math.max(0, order.remainingSeconds() - elapsed);
        return Component.translatable("hud.mozzarella.meituan.order_line", customer, goods, status,
                timeComponent(remaining));
    }

    /** 剩余秒数：与 HUD 一致——≤10 秒转红，否则青色。 */
    private static Component timeComponent(int remainingSeconds) {
        return Component.literal(String.valueOf(remainingSeconds)).withStyle(
                remainingSeconds <= 10 ? net.minecraft.ChatFormatting.RED
                        : net.minecraft.ChatFormatting.AQUA);
    }

    /**
     * 服务端推来新的一份"待接取"之后，把窗口就地刷新一遍（按钮要按新列表重建）。
     * 供收包方调用——{@code init()} / {@code clearWidgets()} 都是 protected，只能在类内叫。
     */
    public void refreshFromState() {
        this.clearWidgets();
        this.init();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
