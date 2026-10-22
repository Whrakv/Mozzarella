package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：站在电梯间上按了<b>跳跃</b>（Bug 修复 132）。
 *
 * <p>起跳意图只在客户端有（服务端拿不到"按下跳跃"的信号，只能靠 deltaMovement 猜，经常错过那一帧），
 * 所以由客户端在起跳帧发包；服务端收到后校验脚下确实是电梯间 → 传送到同组上一层。
 * 潜行下移仍在服务端用潜行键状态边沿检测（那条此前一直正常）。</p>
 */
public record ElevatorJumpPayload() implements CustomPacketPayload {

    public static final Type<ElevatorJumpPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "elevator_jump"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ElevatorJumpPayload> CODEC =
            StreamCodec.unit(new ElevatorJumpPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
