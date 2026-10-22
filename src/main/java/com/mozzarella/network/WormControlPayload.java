package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：本 tick 操控【蛆】的按键位。
 *
 * <p>与遥控小车的 {@code RcControlPayload} 同一个套路（每 tick 一包、位图、服务端校验身份），
 * 但动作位不一样，所以另开一条，别把两边的语义搅在一起。</p>
 */
public record WormControlPayload(int wormId, int bits) implements CustomPacketPayload {

    public static final int BIT_LEFT = 1;
    public static final int BIT_RIGHT = 1 << 1;
    public static final int BIT_JUMP = 1 << 2;
    /** 松手：结束操控，虫子当场消失。 */
    public static final int BIT_STOP = 1 << 3;
    /** W：向前爬。 */
    public static final int BIT_FORWARD = 1 << 4;
    /** S：往回退（半速）。 */
    public static final int BIT_BACK = 1 << 5;

    public static final Type<WormControlPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "worm_control"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WormControlPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public WormControlPayload decode(RegistryFriendlyByteBuf buf) {
                    return new WormControlPayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, WormControlPayload payload) {
                    buf.writeVarInt(payload.wormId());
                    buf.writeVarInt(payload.bits());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
