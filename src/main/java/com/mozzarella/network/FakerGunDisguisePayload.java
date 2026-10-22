package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：某人刚开了一枪【伪造枪】，接下来 {@code ticks} 刻里
 * <b>在别人眼中</b>他手上一直是左轮，哪怕他早就换成了别的东西。
 *
 * <p>要广播给所有人而不只是他自己：手持物的第三人称渲染跑在<b>观察者</b>的客户端上。
 * 与 {@code JudasShadowStatePayload} 同一个道理。</p>
 *
 * <p>注意这只改渲染、不动物品——所以伪装期间他捅刀照样是刀声，
 * 正是投稿备注里"声音不会被消音，比如刀声"要的效果。{@code ticks <= 0} 表示立即解除。</p>
 */
public record FakerGunDisguisePayload(UUID player, int ticks) implements CustomPacketPayload {

    public static final Type<FakerGunDisguisePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_gun_disguise"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerGunDisguisePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerGunDisguisePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerGunDisguisePayload(buf.readUUID(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerGunDisguisePayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeVarInt(payload.ticks());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
