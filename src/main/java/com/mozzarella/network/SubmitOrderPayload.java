package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：确认下单，下标对应 {@link OrderMachineEntriesPayload} 里的序号。
 * 服务端会重新现算一遍报价，下标越界 / 钱不够则订单不成立。
 */
public record SubmitOrderPayload(int index) implements CustomPacketPayload {

    public static final Type<SubmitOrderPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "submit_order"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SubmitOrderPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SubmitOrderPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SubmitOrderPayload(buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SubmitOrderPayload payload) {
                    buf.writeVarInt(payload.index());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
