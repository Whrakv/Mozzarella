package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：某个堕化犹大进入/退出了遁影。
 *
 * <p>必须广播给<b>所有人</b>而不只是他自己：隐形判定 {@code Entity#isInvisibleTo} 跑在观察者的
 * 客户端上，而原版 MobEffect 只会同步给效果持有者本人——宿主的亡魂刺客为此专门写了
 * {@code WraithDimensionEffectSync} 做广播，这里是同样的道理。</p>
 *
 * <p>{@code birthright} 一并带上：持有【长子名分】时影子要画得更大，而那也是客户端的事。</p>
 *
 * <p>{@code remainingTicks}/{@code maxTicks} 是服务端权威的遁影剩余/最大时长（Bug 修复 72/73）：
 * 进度条不再由客户端拿"进入时刻 + 基础时长"自己推——穿人加成会顶长服务端时长，客户端按旧算法
 * 推必然提前归零，于是出现"条没了人还在影子里"。服务端在进入、退出、每次穿人加成时广播最新值，
 * 客户端在两次广播之间按收到时刻线性递减即可。{@code active=false} 时两个时长均为 0。</p>
 */
public record JudasShadowStatePayload(UUID judas, boolean active, boolean birthright,
        int remainingTicks, int maxTicks)
        implements CustomPacketPayload {

    public static final Type<JudasShadowStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_shadow_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, JudasShadowStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public JudasShadowStatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new JudasShadowStatePayload(buf.readUUID(), buf.readBoolean(), buf.readBoolean(),
                            buf.readVarInt(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, JudasShadowStatePayload payload) {
                    buf.writeUUID(payload.judas());
                    buf.writeBoolean(payload.active());
                    buf.writeBoolean(payload.birthright());
                    buf.writeVarInt(payload.remainingTicks());
                    buf.writeVarInt(payload.maxTicks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
