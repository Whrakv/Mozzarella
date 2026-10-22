package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：某位亡命凑so 进入 / 退出了【隐匿行踪】的"不被直觉透视"状态
 * （Bug 172）。
 *
 * <p>直觉高亮（红轮廓 / 透视）是<b>观察者自己的客户端</b>算出来的——宿主
 * {@code InstinctManager} 的着色跑在每一名旁观玩家的机器上，所以这份 10 秒免疫必须
 * <b>广播给所有人</b>，客户端把"谁免疫到几刻"记在本地账本
 * （{@link com.mozzarella.role.InstinctImmunityClientState}）里，直觉通用事件
 * {@code ALIVE_COMMON_BEFORE_EVENT} 发现目标免疫 → 直接短路不画轮廓。</p>
 *
 * <p>{@code remainingTicks} = 免疫剩余刻数（进入时 = 秒 × 20，开枪失效 = 0）。
 * 客户端收到时用自己的 {@code level.getGameTime()} 折算成绝对到期时刻，
 * 跨网络延迟不会把免疫时长拖长或截短。</p>
 */
public record InstinctImmunityPayload(UUID player, int remainingTicks)
        implements CustomPacketPayload {

    public static final Type<InstinctImmunityPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "instinct_immunity"));

    public static final StreamCodec<RegistryFriendlyByteBuf, InstinctImmunityPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public InstinctImmunityPayload decode(RegistryFriendlyByteBuf buf) {
                    return new InstinctImmunityPayload(buf.readUUID(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, InstinctImmunityPayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeVarInt(payload.remainingTicks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
