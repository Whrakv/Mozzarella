package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：接管/归还观众的视角。
 *
 * <p>{@code entityId} 为直播设备的实体 id；{@code enable} 为 false 时把视角还给玩家本人。
 * 与遥控摄影车用的是同一套 {@code setCameraEntity} 机制。</p>
 */
public record LivestreamViewPayload(boolean enable, int entityId) implements CustomPacketPayload {

    public static final Type<LivestreamViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "livestream_view"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LivestreamViewPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public LivestreamViewPayload decode(RegistryFriendlyByteBuf buf) {
                    return new LivestreamViewPayload(buf.readBoolean(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, LivestreamViewPayload payload) {
                    buf.writeBoolean(payload.enable());
                    buf.writeVarInt(payload.entityId());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
