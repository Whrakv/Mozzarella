package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 橘雪莉本人：当前力度（0 = 轻轻一拳，1 = 重拳出击，2 = 全力投掷）。
 * 客户端据此把技能栏的名字换成对应的【怪力·…】。
 */
public record SheriiModePayload(int mode) implements CustomPacketPayload {

    public static final Type<SheriiModePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sherii_mode"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SheriiModePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SheriiModePayload decode(RegistryFriendlyByteBuf buf) {
                    return new SheriiModePayload(buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SheriiModePayload payload) {
                    buf.writeVarInt(payload.mode());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
