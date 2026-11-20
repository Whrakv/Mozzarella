package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端 → 希罗本人：长按「超凡升天」期间，她的屏幕在 ticks 内缓慢变白。 */
public record HiroChannelFlashPayload(int ticks) implements CustomPacketPayload {

    public static final Type<HiroChannelFlashPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hiro_channel_flash"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HiroChannelFlashPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HiroChannelFlashPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HiroChannelFlashPayload(buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HiroChannelFlashPayload payload) {
                    buf.writeVarInt(payload.ticks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
