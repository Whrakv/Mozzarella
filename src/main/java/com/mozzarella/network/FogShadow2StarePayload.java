package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 被显形的那个人：把脸转向雾影，并在这几刻里钉住。
 *
 * <p>「无法转动视角」本身由宿主的 {@code TURN_BANED} 管；这一条负责<b>先把脸转过去</b>，
 * 否则他会被钉在原来朝着的方向上，反倒看不见本相。{@code ticks <= 0} 表示解除。</p>
 */
public record FogShadow2StarePayload(int shadowEntityId, int ticks) implements CustomPacketPayload {

    public static final Type<FogShadow2StarePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog_shadow2_stare"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FogShadow2StarePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FogShadow2StarePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FogShadow2StarePayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FogShadow2StarePayload payload) {
                    buf.writeVarInt(payload.shadowEntityId());
                    buf.writeVarInt(Math.max(0, payload.ticks()));
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
