package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 樱羽艾玛本人：她的阶段状态。
 *
 * <p>{@code active} = 是否已经"知晓自己的身份"（false 时会话层把她的职业显示成「平民」，
 * 见 {@code client.mixin.EmaDisguiseMixin}）；{@code stage} 1~3；{@code stage3Used} 决定
 * 技能栏第三阶段的名字是「魔女杀手」还是「魔女杀手（已使用）」。</p>
 */
public record EmaStatePayload(boolean active, int stage, boolean stage3Used)
        implements CustomPacketPayload {

    public static final Type<EmaStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ema_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmaStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public EmaStatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new EmaStatePayload(buf.readBoolean(), buf.readVarInt(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, EmaStatePayload payload) {
                    buf.writeBoolean(payload.active());
                    buf.writeVarInt(payload.stage());
                    buf.writeBoolean(payload.stage3Used());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
