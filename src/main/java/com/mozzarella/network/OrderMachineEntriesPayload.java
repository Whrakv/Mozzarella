package com.mozzarella.network;

import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 服务端 → 客户端：订单机订货界面的报价单。
 * 每条 {kind（0 商店货 / 1 食物 / 2 饮品）, 图标, 折后价}，下标即提交时的序号。
 */
public record OrderMachineEntriesPayload(List<Entry> entries) implements CustomPacketPayload {

    public record Entry(byte kind, ItemStack icon, int price) {
    }

    public static final Type<OrderMachineEntriesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "order_machine_entries"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OrderMachineEntriesPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OrderMachineEntriesPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    java.util.ArrayList<Entry> entries = new java.util.ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        boolean hasIcon = buf.readBoolean();
                        ItemStack icon = hasIcon ? ItemStack.STREAM_CODEC.decode(buf) : ItemStack.EMPTY;
                        entries.add(new Entry(buf.readByte(), icon, buf.readVarInt()));
                    }
                    return new OrderMachineEntriesPayload(entries);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OrderMachineEntriesPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (Entry e : payload.entries()) {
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
