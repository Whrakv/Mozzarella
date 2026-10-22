package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：觉醒后的【麻烦制造者】发动，让客户端弹出「二选一」窗口。
 *
 * <p>{@code keyA} / {@code keyB} 是两个候选事件的<b>显示名 lang key</b>（大多直接复用宿主
 * 的职业名，如 {@code announcement.star.role.noisemaker}），客户端自己翻译。
 * {@code seconds} 是留给玩家的时间，到点服务端会替他随便挑一个。</p>
 */
public record OpenFannyChoicePayload(String keyA, String keyB, int seconds) implements CustomPacketPayload {

    public static final Type<OpenFannyChoicePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_fanny_choice"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenFannyChoicePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OpenFannyChoicePayload decode(RegistryFriendlyByteBuf buf) {
                    return new OpenFannyChoicePayload(buf.readUtf(), buf.readUtf(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenFannyChoicePayload payload) {
                    buf.writeUtf(payload.keyA());
                    buf.writeUtf(payload.keyB());
                    buf.writeVarInt(payload.seconds());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
