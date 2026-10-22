package com.mozzarella.client;

import com.mozzarella.network.TonoHannaShopRefreshPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * 远野汉娜的客户端部分（1.14.0.0-alpha.21）。
 *
 * <p>只有一件事：收到服务端的 {@link TonoHannaShopRefreshPayload} 时，如果正开着背包界面，
 * 就把界面重建一次（第 65 项）。宿主的 {@code LimitedInventoryScreen} 只在 {@code init()}
 * 里拼一次商品格子，而汉娜商店的内容跟着背包走（见 {@code TonoHannaRole#getShopEntries(Player)}）——
 * 买下扫帚之后若不重建，界面上会继续摆着一条已经不该卖的商品。</p>
 *
 * <p>重建走宿主公开的 {@code LimitedInventoryScreen#reinit()}（清空控件 + 再跑 init），
 * 不需要我们自己去 new 一个界面。</p>
 */
public final class TonoHannaClient {

    private TonoHannaClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(TonoHannaShopRefreshPayload.TYPE, (payload, context) -> {
            Minecraft mc = context.client();
            mc.execute(() -> {
                if (mc.screen instanceof io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen screen) {
                    screen.reinit();
                }
            });
        });
    }
}
