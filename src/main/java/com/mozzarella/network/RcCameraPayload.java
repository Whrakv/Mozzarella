package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：开始/结束遥控“镜头”小车。enable=true 时客户端把视角切到车上
 * （{@code Minecraft.setCameraEntity}，参考宿主监控摄像头 {@code SecurityCameraModePayload} 的做法），
 * false 时切回自己。
 */
public record RcCameraPayload(int carId, boolean enable) implements CustomPacketPayload {

    public static final Type<RcCameraPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "rc_camera"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RcCameraPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public RcCameraPayload decode(RegistryFriendlyByteBuf buf) {
                    return new RcCameraPayload(buf.readVarInt(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RcCameraPayload payload) {
                    buf.writeVarInt(payload.carId());
                    buf.writeBoolean(payload.enable());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
