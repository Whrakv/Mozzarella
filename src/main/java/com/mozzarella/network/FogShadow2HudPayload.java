package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 雾影·改本人：右下角 HUD 的恐惧累计与蔓延次数（Bug 修复 146）。
 *
 * <p>恐惧累计/蔓延次数原来走 actionbar 文本（每 10 tick {@code displayClientMessage}），
 * 与技能键提示叠在一起；现改为客户端右下角两行常驻渲染。数据仍由服务端权威推送——
 * 只有雾影自己收得到（发给对应玩家的单人包）。</p>
 */
public record FogShadow2HudPayload(int fear, int winThreshold, int spreadLeft, boolean manifesting)
        implements CustomPacketPayload {

    public static final Type<FogShadow2HudPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog_shadow2_hud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FogShadow2HudPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FogShadow2HudPayload decode(RegistryFriendlyByteBuf buf) {
                    return new FogShadow2HudPayload(buf.readVarInt(), buf.readVarInt(),
                            buf.readVarInt(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FogShadow2HudPayload payload) {
                    buf.writeVarInt(payload.fear());
                    buf.writeVarInt(payload.winThreshold());
                    buf.writeVarInt(payload.spreadLeft());
                    buf.writeBoolean(payload.manifesting());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
