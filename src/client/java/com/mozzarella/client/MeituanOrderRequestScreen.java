package com.mozzarella.client;

import java.util.UUID;

import com.mozzarella.network.MeituanOrderDecisionPayload;
import com.mozzarella.network.MeituanOrderRequestPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 外卖员的接单界面（需求 5 补：待表态的订单不能只有一行 actionbar 文字）：有一笔订单在等他表态时由服务端推下来
 * （{@link MeituanOrderRequestPayload}），居中显示「顾客名 + 金额 + 种类」与两个按钮。
 *
 * <p>点任一按钮 = 把 {@link MeituanOrderDecisionPayload} 发回服务端并关窗；接不接得下来、
 * 拒单退款与失去职业操守这些仍由服务端 {@code MeituanOrders.acceptPending / rejectPending}
 * 说了算——客户端只是"把按钮显示出来"，不做任何本地判定。</p>
 *
 * <p>写法照 {@link HaiqingGuidanceSelectScreen}：极简自绘屏，{@code render} 里
 * {@code super.render} 必须放最前（1.20.5 起它第一句就是 renderBackground，自绘放前面会被糊掉），
 * {@code isPauseScreen()} 返回 false（对局中不暂停）。</p>
 */
public class MeituanOrderRequestScreen extends Screen {

    private static final int BTN_W = 100;
    private static final int BTN_H = 20;
    private static final int BTN_GAP = 8;

    /**
     * 本界面显示那笔请求的<b>顾客 UUID</b>（请求的唯一标识，随 S2C 包下来）。回包时原样带回，
     * 服务端据此定位 PENDING 里那一笔——不能再靠"服务端会按最新那笔认账"（重推旧请求时会接错单）。
     */
    private final UUID customer;
    /** 顾客名（服务端推下来；顾客离线等极端情况下可能为空）。 */
    private final String customerName;
    /** 顾客实付金额（金币）。 */
    private final int price;
    /** 订单种类：{@code MeituanOrders.Kind} 的 ordinal（0 商店货 / 1 食物 / 2 饮品）。 */
    private final byte kind;

    public MeituanOrderRequestScreen(MeituanOrderRequestPayload payload) {
        super(Component.translatable("screen.mozzarella.meituan.order_request"));
        this.customer = payload.customer();
        this.customerName = payload.customerName();
        this.price = payload.price();
        this.kind = payload.kind();
    }

    @Override
    protected void init() {
        // 按钮放在文字块（标题 + 三行信息，最下面一行的底约在中心线 +9）下方，留出空隙不压字
        int y = this.height / 2 + 24;
        // 左「接单」右「拒单」：接单是常态操作，放左边顺手位置。
        addRenderableWidget(Button.builder(Component.translatable("gui.mozzarella.meituan.accept"),
                button -> decide(true))
                .bounds(this.width / 2 - BTN_W - BTN_GAP / 2, y, BTN_W, BTN_H).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.mozzarella.meituan.reject"),
                button -> decide(false))
                .bounds(this.width / 2 + BTN_GAP / 2, y, BTN_W, BTN_H).build());
    }

    /**
     * 表态：发包 → 关窗（服务端随后还会推别的请求或 active=false，此时屏幕已经不是它了，无副作用）。
     *
     * <p>回包里带上本界面显示那笔的<b>顾客 UUID</b>：服务端按标识找出 PENDING 里对应的请求再处理，
     * 界面显示哪笔就接/拒哪笔。旧实现只发一个布尔、由服务端认"当前最新那笔"，一旦服务端把剩余
     * 的旧请求重推上来（接/拒掉一笔后还有别的请求时就会），认账口径就会与屏幕上的内容错位。</p>
     */
    private void decide(boolean accept) {
        ClientPlayNetworking.send(new MeituanOrderDecisionPayload(customer, accept));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.5 起 Screen#render 第一句就是 renderBackground，自绘必须放在 super 之后
        super.render(graphics, mouseX, mouseY, partialTick);
        int cx = this.width / 2;
        int y = this.height / 2 - 46;
        graphics.drawCenteredString(this.font, this.title, cx, y, 0xFFA0CBF5);
        // 保密发货（meituanKnowCustomer）：顾客匿名时服务端下发空串，这里与订单 HUD 落同一个「匿名顾客」
        Component customerLine = customerName == null || customerName.isEmpty()
                ? Component.translatable("hud.mozzarella.meituan.anonymous_customer")
                : Component.translatable("screen.mozzarella.meituan.customer", customerName);
        graphics.drawCenteredString(this.font, customerLine, cx, y + 20, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.mozzarella.meituan.price", price),
                cx, y + 34, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.mozzarella.meituan.kind", kindName()),
                cx, y + 48, 0xFFFFFFFF);
    }

    /** 种类文案：商店货没有现成键（HUD 那边按货物栈显示），食物/饮品沿用物品名那两个键。 */
    private Component kindName() {
        return switch (kind) {
            case 1 -> Component.translatable("item.mozzarella.meituan.food");
            case 2 -> Component.translatable("item.mozzarella.meituan.drink");
            default -> Component.translatable("item.mozzarella.meituan.shop");
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
