package com.mozzarella.network;

import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → <b>外卖员本人</b>：【接单机】窗口的内容（第 136 项）。
 *
 * <p>{@code entries} 是<b>待接取</b>的那些订单请求（已接取的订单走既有那条
 * {@code MeituanOrdersSyncPayload}，客户端 {@code MeituanClientState} 里已经有整份快照，
 * 不必在这条包里重复）。</p>
 *
 * <p>{@code open}：true = 玩家刚用【接单机】右键，客户端<b>开窗</b>；
 * false = 只是"窗口开着的话顺手刷新一下"，客户端不得主动弹窗（比如接/拒一笔之后）。</p>
 */
public record MeituanOrderBoardPayload(List<Entry> entries, boolean open)
        implements CustomPacketPayload {

    /**
     * @param customer        顾客 UUID（回 {@code MeituanOrderDecisionPayload} 时原样带回）
     * @param name            顾客名；保密发货（{@code meituanKnowCustomer=false}）时为空串
     * @param displayKey      订单货物显示名的**翻译键**（第 179 项：客户端按自己的语言解析）
     * @param displayName     服务端解析出来的兜底文本（键在客户端语言里不存在时用它）
     * @param price           顾客实付金额
     * @param kind            订单种类（{@code MeituanOrders.Kind} 的 ordinal）
     * @param remainingSeconds 收到这一刻的剩余表态秒数（客户端自行倒数）
     */
    public record Entry(UUID customer, String name, String displayKey, String displayName, int price,
            byte kind, int remainingSeconds) {
    }

    public static final Type<MeituanOrderBoardPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "meituan_order_board"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeituanOrderBoardPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MeituanOrderBoardPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    java.util.ArrayList<Entry> entries = new java.util.ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                                buf.readVarInt(), buf.readByte(), buf.readVarInt()));
                    }
                    return new MeituanOrderBoardPayload(entries, buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MeituanOrderBoardPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (Entry e : payload.entries()) {
                        buf.writeUUID(e.customer());
                        buf.writeUtf(e.name());
                        buf.writeUtf(e.displayKey());
                        buf.writeUtf(e.displayName());
                        buf.writeVarInt(e.price());
                        buf.writeByte(e.kind());
                        buf.writeVarInt(e.remainingSeconds());
                    }
                    buf.writeBoolean(payload.open());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
