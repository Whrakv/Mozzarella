package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：我这一下打在了【假玩家】{@code dummyId} 身上。
 *
 * <p><b>为什么要自己发一条</b>：宿主每把武器发的攻击包都不一样——刀是
 * {@code KnifeStabPayload}、大多数枪是 {@code GunShootPayload}、狙击枪是
 * {@code SniperShootPayload}、消防斧是 {@code FireAxeStabPayload}，而最后那个的接收端
 * 是 {@code ModPacketsReciever} 里一个匿名 lambda，方法名由编译器生成，钩上去等于给自己埋雷。
 * 与其一把武器一条 mixin，不如客户端认出假人时统一自己报一条，服务端一处收。</p>
 *
 * <p>它只是<b>补充</b>：{@code FakerDummyKnifeHitMixin} / {@code FakerDummyGunHitMixin}
 * 那两条服务端兜底照旧在（后者还会自己再射一条线），{@code markHit} 本身是幂等的，重复报无害。</p>
 */
public record FakerDummyHitPayload(int dummyId) implements CustomPacketPayload {

    public static final Type<FakerDummyHitPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_dummy_hit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerDummyHitPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerDummyHitPayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerDummyHitPayload(buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerDummyHitPayload payload) {
                    buf.writeVarInt(payload.dummyId());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
