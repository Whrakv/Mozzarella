package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：命运少女在选择窗口里点了谁，想把【命运的指引】的邀请发给这名杀手同伙。
 *
 * <p>只是提议——目标是否合法（仍存活、仍是杀手阵营、不是自己）由服务端
 * {@code HaiqingInvite.select} 再校验一次。</p>
 */
public record HaiqingGuidanceSelectPayload(UUID target) implements CustomPacketPayload {

    public static final Type<HaiqingGuidanceSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "haiqing_guidance_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingGuidanceSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingGuidanceSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HaiqingGuidanceSelectPayload(buf.readUUID());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingGuidanceSelectPayload payload) {
                    buf.writeUUID(payload.target());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
