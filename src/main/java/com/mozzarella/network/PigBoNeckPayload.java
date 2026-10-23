package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 波奇【辘轳首·伸长】的状态，全服广播（别人要看见那根长条，本人要接管相机）。
 *
 * <p>只在状态<b>切换</b>时发：开始伸、开始收、结束。中间的长度由各客户端按
 * {@code speed} 自己逐 tick 推，与服务端用同一套规则（见 {@code PigBoNeck#advance}），
 * 所以不用每 tick 同步。</p>
 *
 * @param phase  {@link #PHASE_NONE} / {@link #PHASE_EXTEND} / {@link #PHASE_RETRACT}
 * @param yaw    伸出方向（开始伸的那一刻的视线），度
 * @param pitch  同上
 * @param maxLen 这次最远能伸到哪（已按墙截短），格
 * @param length 发包这一刻的长度，格
 * @param speed  每 tick 伸缩多少格
 */
public record PigBoNeckPayload(UUID player, byte phase, float yaw, float pitch,
        float maxLen, float length, float speed) implements CustomPacketPayload {

    public static final byte PHASE_NONE = 0;
    public static final byte PHASE_EXTEND = 1;
    public static final byte PHASE_RETRACT = 2;

    public static final Type<PigBoNeckPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo_neck"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigBoNeckPayload> CODEC = new StreamCodec<>() {
        @Override
        public PigBoNeckPayload decode(RegistryFriendlyByteBuf buf) {
            return new PigBoNeckPayload(UUIDUtil.STREAM_CODEC.decode(buf), buf.readByte(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, PigBoNeckPayload payload) {
            UUIDUtil.STREAM_CODEC.encode(buf, payload.player());
            buf.writeByte(payload.phase());
            buf.writeFloat(payload.yaw());
            buf.writeFloat(payload.pitch());
            buf.writeFloat(payload.maxLen());
            buf.writeFloat(payload.length());
            buf.writeFloat(payload.speed());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
