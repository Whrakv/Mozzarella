package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：命运少女在【命运的指引】的选择窗口里点了<b>两名存活玩家</b>并确认。
 *
 * <p>只是提议——两人是否仍然存活、是否互斥、要走的到底是"直接互换"还是"旧版邀请函"流程，
 * 全部由服务端 {@code HaiqingInvite.select} 再校验一次。</p>
 */
public record HaiqingGuidanceSelectPayload(UUID first, UUID second) implements CustomPacketPayload {

    public static final Type<HaiqingGuidanceSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "haiqing_guidance_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingGuidanceSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingGuidanceSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HaiqingGuidanceSelectPayload(buf.readUUID(), buf.readUUID());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingGuidanceSelectPayload payload) {
                    buf.writeUUID(payload.first());
                    buf.writeUUID(payload.second());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
