package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端 → 全场：死亡回溯触发时的全屏白光。 */
public record HiroFlashPayload() implements CustomPacketPayload {

    public static final Type<HiroFlashPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hiro_flash"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HiroFlashPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HiroFlashPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HiroFlashPayload();
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HiroFlashPayload payload) {
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
