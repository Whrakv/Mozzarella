package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 【黑月大剑】彩蛋：本局三四是否已买下黑月大剑（职业名显示为「不得其名」）。发给所有人。 */
public record DarkMoonNamelessPayload(boolean nameless) implements CustomPacketPayload {

    public static final Type<DarkMoonNamelessPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "dark_moon_nameless"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DarkMoonNamelessPayload> CODEC = new StreamCodec<>() {
        @Override
        public DarkMoonNamelessPayload decode(RegistryFriendlyByteBuf buf) {
            return new DarkMoonNamelessPayload(buf.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, DarkMoonNamelessPayload payload) {
            buf.writeBoolean(payload.nameless());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
