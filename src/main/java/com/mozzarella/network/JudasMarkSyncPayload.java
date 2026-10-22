package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 堕化犹大：某个玩家身上的暗影标记变成了几层。
 *
 * <p>只发给犹大自己：标记层数是他的情报，别人不该看到。客户端拿它来决定杀手直觉里
 * 谁该被染成"再补一刀就死"的黄色。</p>
 */
public record JudasMarkSyncPayload(UUID target, int marks) implements CustomPacketPayload {

    public static final Type<JudasMarkSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_mark_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, JudasMarkSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public JudasMarkSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    return new JudasMarkSyncPayload(buf.readUUID(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, JudasMarkSyncPayload payload) {
                    buf.writeUUID(payload.target());
                    buf.writeVarInt(payload.marks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
