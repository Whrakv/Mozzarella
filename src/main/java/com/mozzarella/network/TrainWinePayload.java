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
 * <p>同一人再收到一条同段 bgm 的开始包＝延长（客户端只改总时长，音乐接着放）。</p>
 *
 * @param entityId      喝酒的那位
 * @param clip          放第几段 bgm（1 起）；0 = 提前结束（死了 / 对局结束）；{@link #FOLLOW} = 跟着 leaderId 弹
 * @param durationTicks 从开始算起的总时长（延长后是新的总时长）
 * @param radius        听得见的范围（格）
 * @param leaderId      跟着弹时，领头上头那位的实体 id；其余情况 -1
 */
public record TrainWinePayload(int entityId, byte clip, int durationTicks, float radius, int leaderId)
        implements CustomPacketPayload {

    /** 跟着别人的 bgm 弹（不放音乐）。 */
    public static final byte FOLLOW = -1;

    public static final Type<TrainWinePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "train_wine"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrainWinePayload> CODEC = new StreamCodec<>() {
        @Override
        public TrainWinePayload decode(RegistryFriendlyByteBuf buf) {
            return new TrainWinePayload(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readFloat(),
                    buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TrainWinePayload payload) {
            buf.writeVarInt(payload.entityId());
            buf.writeByte(payload.clip());
            buf.writeVarInt(payload.durationTicks());
            buf.writeFloat(payload.radius());
            buf.writeVarInt(payload.leaderId());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
