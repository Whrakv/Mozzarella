package com.mozzarella.network;

import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 服务端 → 客户端：订单机报价的<b>静默刷新</b>（Bug 修复 119）。
 *
 * <p>与 {@link OrderMachineEntriesPayload} 的区别：这是对"UI 开着但职业变了"的回应，
 * 客户端收到后<b>只更新已打开的界面，绝不弹窗</b>——旧版职业变化直接复用打开那份 payload，
 * 于是没开 UI（甚至没订单机）的玩家也被弹开一次购买界面（Bug 修复 61 已拆掉那层推送）。
 * 现在由客户端在检测到职业变化且 UI 正开着时主动请求（{@link OrderMachineRefreshRequestPayload}），
 * 服务端回这份刷新包，UI 没开时客户端直接忽略。</p>
 */
public record OrderMachineRefreshPayload(List<OrderMachineEntriesPayload.Entry> entries)
        implements CustomPacketPayload {

    public static final Type<OrderMachineRefreshPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "order_machine_refresh"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OrderMachineRefreshPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OrderMachineRefreshPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    java.util.ArrayList<OrderMachineEntriesPayload.Entry> entries = new java.util.ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        boolean hasIcon = buf.readBoolean();
                        ItemStack icon = hasIcon ? ItemStack.STREAM_CODEC.decode(buf) : ItemStack.EMPTY;
                        entries.add(new OrderMachineEntriesPayload.Entry(buf.readByte(), icon, buf.readVarInt()));
                    }
                    return new OrderMachineRefreshPayload(entries);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OrderMachineRefreshPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (OrderMachineEntriesPayload.Entry e : payload.entries()) {
                        buf.writeBoolean(!e.icon().isEmpty());
                        if (!e.icon().isEmpty()) {
                            ItemStack.STREAM_CODEC.encode(buf, e.icon());
                        }
                        buf.writeByte(e.kind());
                        buf.writeVarInt(e.price());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
