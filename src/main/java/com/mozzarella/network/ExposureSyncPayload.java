package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：通知某个观察者对<b>某一具体古明地恋</b>"暴露"状态的变化
 * （Bug 修复 42：暴露按恋恋维度记录——识破一个恋恋不再让所有恋恋一起被看见）。
 * {@code exposed=true} 加入追踪（该观察者能看见这具恋恋、恋恋的直觉对其显红），
 * {@code exposed=false} 移除。
 *
 * <p>同一个包会同时发给古明地恋本人（用于自身直觉红光）与被暴露的观察者（用于让其看见古明地恋）。
 * 见 {@link com.mozzarella.role.KoishiRole} 与 {@code MozzarellaClient} 的接收器。</p>
 */
public record ExposureSyncPayload(UUID koishi, UUID observer, boolean exposed) implements CustomPacketPayload {

    public static final Type<ExposureSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "koishi_exposure_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ExposureSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public ExposureSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    return new ExposureSyncPayload(buf.readUUID(), buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ExposureSyncPayload payload) {
                    buf.writeUUID(payload.koishi());
                    buf.writeUUID(payload.observer());
                    buf.writeBoolean(payload.exposed());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
