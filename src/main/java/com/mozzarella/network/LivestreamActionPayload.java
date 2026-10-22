package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：观众对直播的操作。
 *
 * <ul>
 *   <li>{@link #JOIN} 进入直播间（第一次进入会给主播加金币）；</li>
 *   <li>{@link #LEAVE} 退出直播间；</li>
 *   <li>{@link #TOGGLE_CAMERA} 主播切换出镜/不出镜。</li>
 * </ul>
 */
public record LivestreamActionPayload(int action) implements CustomPacketPayload {

    public static final int JOIN = 0;
    public static final int LEAVE = 1;
    public static final int TOGGLE_CAMERA = 2;

    public static final Type<LivestreamActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "livestream_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LivestreamActionPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public LivestreamActionPayload decode(RegistryFriendlyByteBuf buf) {
                    return new LivestreamActionPayload(buf.readByte());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, LivestreamActionPayload payload) {
                    buf.writeByte(payload.action());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
