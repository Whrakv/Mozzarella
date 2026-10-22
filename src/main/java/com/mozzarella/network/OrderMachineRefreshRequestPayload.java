package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：订单机 UI 正开着时职业变了，请求服务端现算一份最新报价。
 *
 * <p>客户端无法自己重算职业商店折扣价（服务端 ShopContent 才有角色商店），所以只发个空请求；
 * 服务端回 {@link OrderMachineRefreshPayload}（只刷新不弹窗）。只在 UI 开着时发送——关了就不再请求，
 * 也就不会把购买界面重新弹出来（Bug 修复 61 拆掉的正是"职业变化一律推送"那条路径）。</p>
 */
public record OrderMachineRefreshRequestPayload() implements CustomPacketPayload {

    public static final Type<OrderMachineRefreshRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "order_machine_refresh_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OrderMachineRefreshRequestPayload> CODEC =
            StreamCodec.unit(new OrderMachineRefreshRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
