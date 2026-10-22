package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：外卖摩托的骑乘输入（骑乘时每 tick 发一次）。
 *
 * <p>1.21.1 服务端不向骑乘实体同步玩家移动输入（xxa/zza 在骑乘时不会更新），
 * 照 {@code RcControlPayload} 的老路：客户端采输入、按位打包，服务端校验
 * 发送者是该摩托的控制乘客后写入实体，由实体 tick 消费（Bug 修复 13）。</p>
 */
public record MotorcycleControlPayload(int bikeId, int bits) implements CustomPacketPayload {

    public static final int BIT_FORWARD = 1;
    public static final int BIT_BACK = 2;
    public static final int BIT_LEFT = 4;
    public static final int BIT_RIGHT = 8;

    public static final Type<MotorcycleControlPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "motorcycle_control"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MotorcycleControlPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MotorcycleControlPayload decode(RegistryFriendlyByteBuf buf) {
                    return new MotorcycleControlPayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MotorcycleControlPayload payload) {
                    buf.writeVarInt(payload.bikeId());
                    buf.writeVarInt(payload.bits());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
