package com.mozzarella.client;

import java.util.List;

import com.mozzarella.role.MeituanRole;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 外卖员的订单 HUD：屏幕右侧列出全部进行中订单——顾客名（配 {@code meituanKnowCustomer=false}
 * 时只显示「匿名顾客」）、货物、剩余秒数；未取到货的取货单标「待取货」，快超时变红。
 *
 * <p>配 {@code meituanHideGoodsInfo=true}（默认）时，<b>普通订单</b>不显示货物名而是显示
 * 「未知货物」——服务端那份快照里本来就没带货物栈（见 {@code MeituanOrders#hidesGoods}），
 * 这里只是把"看不见"如实画出来；取货订单照旧显示货物。</p>
 *
 * <p>倒计时按客户端模拟（见 {@link MeituanClientState} 的注释），服务端只在订单变动时推快照。</p>
 */
public final class MeituanOrderHud {

    private MeituanOrderHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(MeituanRole.ID, MeituanOrderHud::render);
    }

    private static void render(FakeGuiGraphics context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) {
            return;
        }
        if (client.player.isSpectator()) {
            return;
        }
        List<MeituanClientState.ClientOrder> orders = MeituanClientState.orders();
        if (orders.isEmpty()) {
            return;
        }
        Font font = client.font;
        com.mozzarella.config.MozzarellaConfig cfg = com.mozzarella.config.MozzarellaConfig.get();
        long elapsedSeconds = Math.max(0, client.level.getGameTime() - MeituanClientState.receivedAtGameTime()) / 20;
        // 1.13.0.4 优化：开启距离显示时，先把所有玩家到自己的距离算成一张 UUID→米 的查表，
        // 订单循环直接查表——不再"每订单 × 每帧 × 全玩家"反复扫描（多笔订单下差一个数量级）。
        java.util.Map<java.util.UUID, Integer> distances = null;
        if (cfg.meituanShowDeliveryDistance) {
            distances = new java.util.HashMap<>();
            for (net.minecraft.client.player.AbstractClientPlayer p : client.level.players()) {
                distances.put(p.getUUID(), (int) p.distanceTo(client.player));
            }
        }
        int y = context.guiHeight() / 2 + 8;
        for (MeituanClientState.ClientOrder order : orders) {
            int remaining = Math.max(0, order.remainingSeconds() - (int) elapsedSeconds);
            Component customer = order.name().isEmpty()
                    ? Component.translatable("hud.mozzarella.meituan.anonymous_customer")
                    : Component.literal(order.name());
            Component goods;
            if (order.goodsHidden()) {
                // 【隐藏货物信息】：普通订单的货物栈压根没下发（服务端剥掉了），只能显示"未知货物"
                goods = Component.translatable("hud.mozzarella.meituan.unknown_goods");
            } else if (order.goods().isEmpty()) {
                goods = pickupLabel(order.kind());
            } else {
                goods = order.goods().getHoverName();
            }
            boolean urgent = remaining <= 10;
            Component status = order.hasGoods()
                    ? Component.translatable("hud.mozzarella.meituan.ready").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("hud.mozzarella.meituan.awaiting_pickup").withStyle(ChatFormatting.GRAY);
            Component time = Component.literal(String.valueOf(remaining)).withStyle(
                    urgent ? ChatFormatting.RED : ChatFormatting.AQUA);
            Component line;
            if (cfg.meituanShowDeliveryDistance) {
                Integer d = distances.get(order.customer());
                int dist = d == null ? -1 : d;
                Component distance = dist < 0
                        ? Component.literal("--")
                        : Component.literal(dist + "m").withStyle(ChatFormatting.YELLOW);
                line = Component.translatable("hud.mozzarella.meituan.order_line_dist",
                        customer, goods, status, time, distance);
            } else {
                line = Component.translatable("hud.mozzarella.meituan.order_line",
                        customer, goods, status, time);
            }
            context.drawString(font, line, context.guiWidth() - font.width(line) - 6, y,
                    urgent ? 0xFF5555 : 0xE1E347);
            y += font.lineHeight + 2;
        }
    }

    private static Component pickupLabel(byte kind) {
        return switch (kind) {
            case 1 -> Component.translatable("item.mozzarella.meituan.food");
            case 2 -> Component.translatable("item.mozzarella.meituan.drink");
            default -> Component.literal("?");
        };
    }
}
