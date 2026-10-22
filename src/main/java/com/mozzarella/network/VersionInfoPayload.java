package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：服务端装的是哪个版本的本模组。
 *
 * <p>玩家进服后由 {@code VersionCheck} 发一次，客户端拿它和自己的版本一比，
 * 不一致就弹提示（见 {@code client.VersionCheckClient}）。<b>比对放在客户端</b>，
 * 因为服务端不知道对方装的是哪一版——它只能把自己的版本报过去。</p>
 */
public record VersionInfoPayload(String version) implements CustomPacketPayload {

    public static final Type<VersionInfoPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "version_info"));

    public static final StreamCodec<RegistryFriendlyByteBuf, VersionInfoPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, VersionInfoPayload::version,
                    VersionInfoPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
