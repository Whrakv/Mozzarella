package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：请把「更新公告」页面打开（用户 2026/9/30 新增的公告系统）。
 *
 * <p>公告正文<b>不进包</b>——它是我们 jar 里的
 * {@code assets/mozzarella/texts/update_logs.md}，客户端自己读自己的那份（两边同版本，
 * 顺带也不受聊天栏长度限制）。这条包只负责"什么时候该弹"。</p>
 *
 * <ul>
 *   <li>{@code manual = false}：玩家刚进服务器（版本更新后第一次进来时客户端才真的弹，
 *       "见过没有"记在客户端自己的文件里，见 {@code MozzarellaNewsSeen}）；</li>
 *   <li>{@code manual = true}：玩家自己敲了 {@code /mzrl:news}，<b>每次都弹</b>。</li>
 * </ul>
 */
public record MozzarellaNewsPayload(boolean manual) implements CustomPacketPayload {

    public static final Type<MozzarellaNewsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "news_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MozzarellaNewsPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MozzarellaNewsPayload decode(RegistryFriendlyByteBuf buf) {
                    return new MozzarellaNewsPayload(buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MozzarellaNewsPayload payload) {
                    buf.writeBoolean(payload.manual());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
