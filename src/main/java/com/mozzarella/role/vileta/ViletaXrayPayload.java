package com.mozzarella.role.vileta;

import java.util.UUID;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → <b>维蕾塔本人</b>：【沉沦迷魇】的透视结果。
 *
 * <p>按用户口径是"透视 5 秒半径 5 格内<b>具备杀人能力</b>的玩家"。宿主那套直觉高亮是"每个观察者各算各的颜色"，
 * 但"谁具备杀人能力"只有服务端知道得最准（职业可中途变化），所以我们把落选者名单直接发给本人，
 * 由客户端把这几个玩家染成深紫高亮、5 秒后清除。</p>
 *
 * @param targets 命中的玩家实体 id（{@code int} id 即可，客户端按 id 找实体）
 * @param ticks   持续刻数（0 = 立即清除）
 */
public record ViletaXrayPayload(int[] targets, int ticks) implements CustomPacketPayload {

    public static final Type<ViletaXrayPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("mozzarella", "vileta_xray"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ViletaXrayPayload> CODEC = new StreamCodec<>() {
        @Override
        public ViletaXrayPayload decode(RegistryFriendlyByteBuf b) {
            int n = b.readVarInt();
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) {
                ids[i] = b.readVarInt();
            }
            return new ViletaXrayPayload(ids, b.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf b, ViletaXrayPayload p) {
            int[] ids = p.targets() == null ? new int[0] : p.targets();
            b.writeVarInt(ids.length);
            for (int id : ids) {
                b.writeVarInt(id);
            }
            b.writeVarInt(p.ticks());
        }
    };

    /** 空名单（清除用）。 */
    public static ViletaXrayPayload clear() {
        return new ViletaXrayPayload(new int[0], 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
