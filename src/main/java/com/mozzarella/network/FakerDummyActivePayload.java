package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 伪造家本人：场上是否还存在着<b>属于他自己的</b>假人（Bug 修复 143）。
 *
 * <p>假人在场期间【伪造】的 {@code requestSpawn} 被拦死（Bug 修复 120），技能不可用，
 * 技能名应改显示「暂无法使用」。假人顶谁的脸（{@code FakerDummyEntity.ownerUuid}）
 * 不进 entityData、客户端数不了这个条件，所以由服务端在<b>假人成功生成</b>后发
 * {@code active = true}、在<b>假人消失的每一处收尾</b>（自然消散 / 挨打消散 /
 * 主人死亡 / 结算清理）发 {@code active = false}。只发给假人主人自己。</p>
 */
public record FakerDummyActivePayload(boolean active) implements CustomPacketPayload {

    public static final Type<FakerDummyActivePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_dummy_active"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerDummyActivePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerDummyActivePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerDummyActivePayload(buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerDummyActivePayload payload) {
                    buf.writeBoolean(payload.active());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
