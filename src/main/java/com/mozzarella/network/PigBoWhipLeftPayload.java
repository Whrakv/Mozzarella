package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 普通左键够不到时，客户端请求服务端检查大地之鞭的扩展射程。 */
public record PigBoWhipLeftPayload(int targetId) implements CustomPacketPayload {
    public static final Type<PigBoWhipLeftPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo_whip_left"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigBoWhipLeftPayload> CODEC = new StreamCodec<>() {
        @Override
        public PigBoWhipLeftPayload decode(RegistryFriendlyByteBuf buf) {
            return new PigBoWhipLeftPayload(buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, PigBoWhipLeftPayload payload) {
            buf.writeVarInt(payload.targetId());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
