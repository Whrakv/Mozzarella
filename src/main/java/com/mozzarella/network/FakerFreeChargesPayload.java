package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 伪造家本人：当前剩余的免费购买次数（Bug 修复 87）。
 *
 * <p>伪造家击杀（免费【伪造枪】×1）与假人被攻击（免费【伪造食物】可叠加）的次数由服务端
 * {@code FakerKillState} 记账；客户端右下角 HUD 要常驻显示这两个数，就靠这份广播维护本地副本。</p>
 */
public record FakerFreeChargesPayload(int gunCharges, int foodCharges) implements CustomPacketPayload {

    public static final Type<FakerFreeChargesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_free_charges"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerFreeChargesPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerFreeChargesPayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerFreeChargesPayload(buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerFreeChargesPayload payload) {
                    buf.writeVarInt(payload.gunCharges());
                    buf.writeVarInt(payload.foodCharges());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
