package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 动手打了假玩家的那个人：接下来 {@code ticks} 刻里，视野拉近、并被锁死在
 * 实体 {@code dummyId} 的脸上（投稿原文："视角放大并且消失前只能盯着假玩家面部"）。
 *
 * <p>为什么放客户端做：宿主死亡惩罚的 {@code limitCameraUUID} 是每 tick 在服务端改朝向再同步下来的，
 * 用在这种 1.5 秒的短促惩罚上会因为网络往返而一顿一顿；本地每帧插值才跟手。
 * {@code ticks <= 0} 表示提前解除（假人被别的原因清掉了）。</p>
 */
public record FakerStarePayload(int dummyId, int ticks) implements CustomPacketPayload {

    public static final Type<FakerStarePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_stare"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerStarePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerStarePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerStarePayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerStarePayload payload) {
                    buf.writeVarInt(payload.dummyId());
                    buf.writeVarInt(payload.ticks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
