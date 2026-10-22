package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → <b>亡命凑so 本人</b>：射击后进入了【隐匿行踪·急行】窗口（Bug 修复 187）。
 *
 * <p>亡命凑so 每次开枪后 5 秒（可配）内技能文本改显【隐匿行踪·急行】，按技能 = 获得加速。
 * 技能名换键跑在本地玩家自己的客户端（{@code RoleSkill$Definition#nameKey} RETURN 注入），
 * 所以<b>只发给本人</b>即可，无需广播全场。</p>
 *
 * <p>{@code remainingTicks} = 窗口剩余刻数（进入时 = 秒 × 20）。客户端收到时用自己的
 * {@code level.getGameTime()} 折算成绝对到期时刻，跨网络延迟不会把窗口拖长或截短。</p>
 */
public record LooseHasteWindowPayload(UUID player, int remainingTicks)
        implements CustomPacketPayload {

    public static final Type<LooseHasteWindowPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "loose_haste_window"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LooseHasteWindowPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public LooseHasteWindowPayload decode(RegistryFriendlyByteBuf buf) {
                    return new LooseHasteWindowPayload(buf.readUUID(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, LooseHasteWindowPayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeVarInt(payload.remainingTicks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
