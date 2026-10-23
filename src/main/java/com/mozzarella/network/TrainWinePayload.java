package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 【列车的酒】上头：开始 / 提前结束。发给同一维度的所有人——
 * 谁听得见由各自客户端按距离算（{@code radius}），弹跳则人人看得见。
 *
 * @param entityId      喝酒的那位
 * @param clip          放第几段 bgm（1 起）；0 = 提前结束（死了 / 对局结束）
 * @param durationTicks 持续多久
 * @param radius        听得见的范围（格）
 */
public record TrainWinePayload(int entityId, byte clip, int durationTicks, float radius)
        implements CustomPacketPayload {

    public static final Type<TrainWinePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "train_wine"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrainWinePayload> CODEC = new StreamCodec<>() {
        @Override
        public TrainWinePayload decode(RegistryFriendlyByteBuf buf) {
            return new TrainWinePayload(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readFloat());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TrainWinePayload payload) {
            buf.writeVarInt(payload.entityId());
            buf.writeByte(payload.clip());
            buf.writeVarInt(payload.durationTicks());
            buf.writeFloat(payload.radius());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
