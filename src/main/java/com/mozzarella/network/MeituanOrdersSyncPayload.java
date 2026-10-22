package com.mozzarella.network;

import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 服务端 → 客户端（只发外卖员本人）：全部进行中订单的整份快照，
 * 客户端据此画 HUD 与顾客透视轮廓。每次订单增删改都推一份。
 *
 * <p>{@code name} 为顾客名（配 {@code meituanKnowCustomer=false} 时为空字符串）；
 * {@code remainingSeconds} 是发送时刻的剩余秒数，客户端自行倒数；
 * {@code hasGoods}：商店货恒为 true，取货单取到货才变 true（轮廓白→职业色）。</p>
 *
 * <p>{@code goodsHidden}：配 {@code meituanHideGoodsInfo=true} 时，<b>普通订单</b>（{@code Kind.SHOP}）
 * 的货物连<b>货物栈本身都不下发</b>（{@code goods} 为空），只带这个标记，客户端 HUD 据此显示
 * 「未知货物」——是真正的信息隐藏，而非"收到了但不画"。取货订单（食物/饮料）不受影响，
 * 该标记恒为 false、货物照常携带。</p>
 */
public record MeituanOrdersSyncPayload(List<Entry> entries) implements CustomPacketPayload {

    public record Entry(UUID customer, String name, byte kind, ItemStack goods, int remainingSeconds,
            boolean hasGoods, boolean goodsHidden) {
    }

    public static final Type<MeituanOrdersSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_orders_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeituanOrdersSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MeituanOrdersSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    java.util.ArrayList<Entry> entries = new java.util.ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        boolean hasStack = buf.readBoolean();
                        ItemStack stack = hasStack ? ItemStack.STREAM_CODEC.decode(buf) : ItemStack.EMPTY;
                        entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readByte(),
                                stack, buf.readVarInt(), buf.readBoolean(), buf.readBoolean()));
                    }
                    return new MeituanOrdersSyncPayload(entries);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MeituanOrdersSyncPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (Entry e : payload.entries()) {
                        // 1.21.1 的 ItemStack 流编解码器不允许空物品，取货单未取货时货物为空——先写个开关
                        boolean hasStack = !e.goods().isEmpty();
                        buf.writeBoolean(hasStack);
                        if (hasStack) {
                            ItemStack.STREAM_CODEC.encode(buf, e.goods());
                        }
                        buf.writeUUID(e.customer());
                        buf.writeUtf(e.name());
                        buf.writeByte(e.kind());
                        buf.writeVarInt(e.remainingSeconds());
                        buf.writeBoolean(e.hasGoods());
                        buf.writeBoolean(e.goodsHidden());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
