package com.mozzarella.network;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Private directive state, sent only to its owner. */
public record RienStatePayload(UUID target, String targetName, int weapon, int karma, int completed,
        int furiosoTicks, boolean unlocked, long revision) implements CustomPacketPayload {
    public static final UUID NONE = new UUID(0, 0);
    public static final Type<RienStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mozzarella", "rien_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RienStatePayload> CODEC = new StreamCodec<>() {
        public RienStatePayload decode(RegistryFriendlyByteBuf b) {
            return new RienStatePayload(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readLong());
        }
        public void encode(RegistryFriendlyByteBuf b, RienStatePayload p) {
            b.writeUUID(p.target); b.writeUtf(p.targetName, 64); b.writeVarInt(p.weapon);
            b.writeVarInt(p.karma); b.writeVarInt(p.completed); b.writeVarInt(p.furiosoTicks);
            b.writeBoolean(p.unlocked); b.writeLong(p.revision);
        }
    };
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
