package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：夏目安安按下【洗脑】某一态的技能键后，让客户端弹出选人窗口。
 * {@code mode}：0=使用物品，1=切换物品，2=瞄准（与 {@code NatsumeBrainwash} 的模式序号一致）。
 */
public record OpenBrainwashSelectPayload(int mode) implements CustomPacketPayload {

    public static final Type<OpenBrainwashSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_brainwash_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBrainwashSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OpenBrainwashSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    return new OpenBrainwashSelectPayload(buf.readByte());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenBrainwashSelectPayload payload) {
                    buf.writeByte(payload.mode());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
