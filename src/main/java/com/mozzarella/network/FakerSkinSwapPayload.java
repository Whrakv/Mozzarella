package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：【欺诈】把 {@code player} 的皮肤换成了 {@code skinOwner} 那张，
 * 持续 {@code ticks} 刻。同样必须广播——玩家皮肤是在观察者的客户端上取的。
 *
 * <p>{@code ticks <= 0} 表示立刻换回本来的皮肤。</p>
 */
public record FakerSkinSwapPayload(UUID player, UUID skinOwner, int ticks) implements CustomPacketPayload {

    public static final Type<FakerSkinSwapPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_skin_swap"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerSkinSwapPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerSkinSwapPayload decode(RegistryFriendlyByteBuf buf) {
                    UUID player = buf.readUUID();
                    UUID skin = buf.readBoolean() ? buf.readUUID() : null;
                    return new FakerSkinSwapPayload(player, skin, buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerSkinSwapPayload payload) {
                    buf.writeUUID(payload.player());
                    boolean has = payload.skinOwner() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.skinOwner());
                    }
                    buf.writeVarInt(payload.ticks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
