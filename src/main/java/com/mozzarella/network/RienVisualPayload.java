package com.mozzarella.network;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Public appearance / animation events. Does not disclose the private directive. */
public record RienVisualPayload(UUID player, int skin, int action) implements CustomPacketPayload {
    public static final int STATE = 0, SLASH = 1, MUSIC = 2, CLEAR = 3, PREVIEW_ON = 4, PREVIEW_OFF = 5;
    public static final Type<RienVisualPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mozzarella", "rien_visual"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RienVisualPayload> CODEC = new StreamCodec<>() {
        public RienVisualPayload decode(RegistryFriendlyByteBuf b) { return new RienVisualPayload(b.readUUID(), b.readVarInt(), b.readVarInt()); }
        public void encode(RegistryFriendlyByteBuf b, RienVisualPayload p) { b.writeUUID(p.player); b.writeVarInt(p.skin); b.writeVarInt(p.action); }
    };
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
