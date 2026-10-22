package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端 → 客户端：伪造家<b>下一具假人</b>顶谁的脸。
 *
 * <p>背包界面那一排头像靠它知道此刻选中的是谁。{@code target} 为 {@code null} = 没指定，
 * 放假人时随机挑一名存活玩家（旧版本的默认行为）。</p>
 *
 * <p>与 {@code FannyDonateStatePayload} 同一个套路：<b>选中谁由服务端说了算</b>，
 * 客户端点头像只是提议，等这份回执到了才改高亮。</p>
 */
public record FakerSkinStatePayload(@Nullable UUID target) implements CustomPacketPayload {

    public static final Type<FakerSkinStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_skin_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerSkinStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerSkinStatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerSkinStatePayload(buf.readBoolean() ? buf.readUUID() : null);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerSkinStatePayload payload) {
                    boolean has = payload.target() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.target());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
