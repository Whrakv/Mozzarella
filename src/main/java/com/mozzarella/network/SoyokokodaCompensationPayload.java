package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → <b>凑so 本人</b>：【隐匿行踪·代偿】是否已就绪（第 134 项）。
 *
 * <p>凑so 上一次射击没打死任何人时，下一次使用【隐匿行踪】会变成【隐匿行踪·代偿】——
 * 技能栏的名字要跟着变，而技能名换键跑在本地玩家自己的客户端上
 * （{@code RoleSkill$Definition#nameKey} 的 RETURN 注入），所以<b>只发给本人</b>。</p>
 *
 * <p>{@code armed} = 此刻是否处于"代偿就绪"状态。状态只在<b>变化</b>时推一次
 * （射空 → true、成功击杀 → false、用掉 → false、开局/结算 → false），
 * 不像急行窗口那样需要倒计时。</p>
 */
public record SoyokokodaCompensationPayload(UUID player, boolean armed)
        implements CustomPacketPayload {

    public static final Type<SoyokokodaCompensationPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "soyokokoda_compensation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SoyokokodaCompensationPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SoyokokodaCompensationPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SoyokokodaCompensationPayload(buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SoyokokodaCompensationPayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeBoolean(payload.armed());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
