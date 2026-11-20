package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 樱羽艾玛本人：阶段③「魔女杀手」面板的候选玩家（只发存活、非平民/警长、非自己）。
 */
public record EmaPanelPayload(List<UUID> candidates) implements CustomPacketPayload {

    public static final Type<EmaPanelPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ema_panel"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmaPanelPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public EmaPanelPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    List<UUID> list = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        list.add(buf.readUUID());
                    }
                    return new EmaPanelPayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, EmaPanelPayload payload) {
                    buf.writeVarInt(payload.candidates().size());
                    for (UUID id : payload.candidates()) {
                        buf.writeUUID(id);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
