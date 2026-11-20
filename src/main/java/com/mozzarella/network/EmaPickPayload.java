package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：樱羽艾玛在阶段③面板里确认要击杀的玩家（客户端已经过一次二次确认）。
 */
public record EmaPickPayload(UUID target) implements CustomPacketPayload {

    public static final Type<EmaPickPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ema_pick"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmaPickPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public EmaPickPayload decode(RegistryFriendlyByteBuf buf) {
                    return new EmaPickPayload(buf.readUUID());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, EmaPickPayload payload) {
                    buf.writeUUID(payload.target());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
