package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：玩家按下了「更新公告」键，请把公告页打开。
 *
 * <p>2.8.19 起公告不再进服自动弹出，改为按键打开（默认 K，可在按键设置里改）。</p>
 */
public record MozzarellaNewsRequestPayload() implements CustomPacketPayload {

    public static final Type<MozzarellaNewsRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "news_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MozzarellaNewsRequestPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MozzarellaNewsRequestPayload decode(RegistryFriendlyByteBuf buf) {
                    return new MozzarellaNewsRequestPayload();
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MozzarellaNewsRequestPayload payload) {
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
