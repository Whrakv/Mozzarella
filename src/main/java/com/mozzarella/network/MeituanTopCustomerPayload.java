package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 外卖员本人：当前<b>完成订单总价最高</b>的下单顾客（Bug 修复 153；1.13.2.12 由"单数"改为"总价"）。
 *
 * <p>每次有订单完成（账本变化）后推送一次；{@code customer} 为 null 表示
 * 还没人完成过交付（不显示）。{@code name} 是交付完成那一刻记下的顾客游戏名——
 * 顾客离线/不在渲染范围时客户端也能显示名字，头像则能取到实体才画。
 * {@code amount} 是该顾客的累计完成订单金额（金币）。
 * 客户端据此在右下角渲染「最佳顾客：[玩家名] [玩家头像]」，参考宿主复仇者
 * （AvengerHud）的玩家头像 HUD。</p>
 */
public record MeituanTopCustomerPayload(UUID customer, String name, int amount) implements CustomPacketPayload {

    public static final Type<MeituanTopCustomerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_top_customer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeituanTopCustomerPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MeituanTopCustomerPayload decode(RegistryFriendlyByteBuf buf) {
                    boolean has = buf.readBoolean();
                    if (!has) {
                        return new MeituanTopCustomerPayload(null, null, 0);
                    }
                    UUID customer = buf.readUUID();
                    boolean hasName = buf.readBoolean();
                    String name = hasName ? buf.readUtf(64) : null;
                    int amount = buf.readVarInt();
                    return new MeituanTopCustomerPayload(customer, name, amount);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MeituanTopCustomerPayload payload) {
                    boolean has = payload.customer() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.customer());
                        String name = payload.name();
                        buf.writeBoolean(name != null);
                        if (name != null) {
                            buf.writeUtf(name, 64);
                        }
                        buf.writeVarInt(payload.amount());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
