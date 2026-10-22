package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：把视角切到【蛆】身上（{@code enable = true}）或切回来。
 *
 * <p>与遥控小车的 {@code RcCameraPayload} 同构，走的也是同一条 {@code setCameraEntity} 路子。</p>
 */
public record WormCameraPayload(int wormId, boolean enable) implements CustomPacketPayload {

    public static final Type<WormCameraPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "worm_camera"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WormCameraPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public WormCameraPayload decode(RegistryFriendlyByteBuf buf) {
                    return new WormCameraPayload(buf.readVarInt(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, WormCameraPayload payload) {
                    buf.writeVarInt(payload.wormId());
                    buf.writeBoolean(payload.enable());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
