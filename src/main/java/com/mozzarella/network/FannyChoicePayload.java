package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：觉醒后的【麻烦制造者】二选一，玩家选了哪一个（0 = 左，1 = 右）。
 */
public record FannyChoicePayload(int index) implements CustomPacketPayload {

    public static final Type<FannyChoicePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fanny_choice"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FannyChoicePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FannyChoicePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FannyChoicePayload(buf.readByte());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FannyChoicePayload payload) {
                    buf.writeByte(payload.index());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
