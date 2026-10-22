package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 被雾影"抓住"的人：接下来 {@code ticks} 刻里，视线被钉死在实体 {@code fogShadowId} 上
 * （投稿原文："你视野内的所有人的目光强制看向你，直至你消失"）。
 *
 * <p>和伪造家的 {@code FakerStarePayload} 是同一个套路，区别是这里<b>不做视野拉近</b>——
 * 那是伪造家盯脸惩罚特有的表现，雾影只要"转过来"。</p>
 *
 * <p>为什么放客户端做：服务端逐 tick 改朝向再同步下来会因网络往返一顿一顿，本地每帧写才跟手。
 * {@code ticks <= 0} 表示提前解除（雾影被打断显形了）。</p>
 */
public record FogShadowStarePayload(int fogShadowId, int ticks) implements CustomPacketPayload {

    public static final Type<FogShadowStarePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog_shadow_stare"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FogShadowStarePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FogShadowStarePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FogShadowStarePayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FogShadowStarePayload payload) {
                    buf.writeVarInt(payload.fogShadowId());
                    buf.writeVarInt(payload.ticks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
