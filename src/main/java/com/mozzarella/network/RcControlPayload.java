package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：“镜头”小车的驾驶输入（遥控或骑乘时每 tick 发一次）。
 * 位定义参考宿主操纵者的 {@code ManipulatorControlInputC2SPacket}。
 * 服务端 {@code RcCarControlManager} 校验发送者是该车的遥控者或骑乘者后转交实体。
 */
public record RcControlPayload(int carId, int bits) implements CustomPacketPayload {

    public static final int BIT_FORWARD = 1;
    public static final int BIT_BACK = 2;
    public static final int BIT_LEFT = 4;
    public static final int BIT_RIGHT = 8;
    /** 拍照（遥控时左键）。 */
    public static final int BIT_PHOTO = 16;
    /** 自爆（遥控时右键）。 */
    public static final int BIT_DETONATE = 32;
    /** 退出遥控（Shift）。 */
    public static final int BIT_STOP = 64;

    public static final Type<RcControlPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "rc_control"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RcControlPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public RcControlPayload decode(RegistryFriendlyByteBuf buf) {
                    return new RcControlPayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RcControlPayload payload) {
                    buf.writeVarInt(payload.carId());
                    buf.writeVarInt(payload.bits());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
