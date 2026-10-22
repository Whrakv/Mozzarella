package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：告诉可可本人自己进入/退出了魔女化。
 *
 * <p>魔女化期间全场所有人都计入千里眼，而千里眼的判定在客户端本地做，
 * 客户端不掌握魔女化状态，所以要单独同步这一个布尔。</p>
 */
public record CocoWitchStatePayload(boolean active) implements CustomPacketPayload {

    public static final Type<CocoWitchStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "coco_witch_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CocoWitchStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public CocoWitchStatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new CocoWitchStatePayload(buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, CocoWitchStatePayload payload) {
                    buf.writeBoolean(payload.active());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
