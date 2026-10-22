package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端确认击杀被「那个」保护挡下时，只通知攻击者显示独立 HUD。 */
public record PigBoBlockedKillPayload() implements CustomPacketPayload {
    public static final PigBoBlockedKillPayload INSTANCE = new PigBoBlockedKillPayload();
    public static final Type<PigBoBlockedKillPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo_blocked_kill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigBoBlockedKillPayload> CODEC = new StreamCodec<>() {
        @Override
        public PigBoBlockedKillPayload decode(RegistryFriendlyByteBuf buf) {
            return INSTANCE;
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, PigBoBlockedKillPayload payload) {
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
