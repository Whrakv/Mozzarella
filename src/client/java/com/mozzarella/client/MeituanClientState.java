package com.mozzarella.client;

import java.util.List;
import java.util.UUID;

import com.mozzarella.network.MeituanOrdersSyncPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * 外卖员客户端的状态快照：服务端每次订单增删改推一份
 * {@link MeituanOrdersSyncPayload}，这里存起来供 HUD 与透视轮廓取用。
 *
 * <p>倒计时是<b>客户端模拟</b>（宿主约定）：以收到快照时的 clientLevel gameTime 为基准，
 * 显示值 = 快照剩余秒数 - 已过秒数。时停/会议期间的几秒偏差可接受。</p>
 */
public final class MeituanClientState {

    /** 客户端侧的一笔订单（数据与 {@code MeituanOrdersSyncPayload.Entry} 一一对应）。 */
    public record ClientOrder(UUID customer, String name, byte kind, ItemStack goods, int remainingSeconds,
            boolean hasGoods, boolean goodsHidden) {
    }

    private static List<ClientOrder> orders = List.of();
    private static long receivedAtGameTime;

    private MeituanClientState() {
    }

    public static void accept(MeituanOrdersSyncPayload payload) {
        orders = payload.entries().stream()
                .map(e -> new ClientOrder(e.customer(), e.name(), e.kind(), e.goods(), e.remainingSeconds(),
                        e.hasGoods(), e.goodsHidden()))
                .toList();
        Minecraft client = Minecraft.getInstance();
        receivedAtGameTime = client.level == null ? 0 : client.level.getGameTime();
    }

    public static List<ClientOrder> orders() {
        return orders;
    }

    /**
     * 对局结束 / 新对局开始：清空快照，别把上一局的订单挂进下一局。
     *
     * <p>1.13.2.25：连倒计时基准 {@code receivedAtGameTime} 一起复位——它以前留着上一局的
     * gameTime，新一局第一次收到快照前若真的画到了旧快照，剩余秒数会算成负数。
     */
    public static void clear() {
        orders = List.of();
        receivedAtGameTime = 0;
    }

    public static long receivedAtGameTime() {
        return receivedAtGameTime;
    }

    public static boolean hasOrder(UUID customer) {
        for (ClientOrder o : orders) {
            if (o.customer().equals(customer)) {
                return true;
            }
        }
        return false;
    }

    /** 该顾客是否有一笔「货已到手」的订单（透视轮廓白 → 职业色的分界）。 */
    public static boolean customerHasGoods(UUID customer) {
        for (ClientOrder o : orders) {
            if (o.customer().equals(customer) && o.hasGoods()) {
                return true;
            }
        }
        return false;
    }
}
