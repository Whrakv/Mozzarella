package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：同步【宿命回响】标记状态的变化。{@code marked=true} 加入标记集合，
 * {@code marked=false} 移除（连锁死亡结算时清理）。广播给所有客户端，但只有命运少女的
 * 直觉视野会用它上色（#A0CBF5 特殊光辉，见 {@code MozzarellaClient} 的直觉着色），
 * 不会向其他玩家泄露标记信息。
 */
public record HaiqingMarkPayload(UUID player, boolean marked) implements CustomPacketPayload {

    public static final Type<HaiqingMarkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing_mark_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingMarkPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingMarkPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HaiqingMarkPayload(buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingMarkPayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeBoolean(payload.marked());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
