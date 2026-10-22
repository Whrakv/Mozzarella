package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 汉娜本人：<b>重建一次背包界面里的商店格子</b>（1.14.0.0-alpha.21 第 65 项）。
 *
 * <p>背景：宿主的 {@code LimitedInventoryScreen} 只在 {@code init()} 里把商品格子拼一次，
 * 而汉娜商店的内容会随背包变化（没有扫帚 → 卖【扫帚】+【为扫帚附魔】；有扫帚 → 只剩附魔；
 * 有魔法扫帚 → 什么都不卖，见 {@code TonoHannaRole#getShopEntries(Player)}）。
 * 买下一把扫帚之后如果界面不重建，就会继续摆着一条已经不该出现的商品——
 * 点下去只会失败并弹"背包里没有扫帚"，看起来像 bug。</p>
 *
 * <p>所以服务端在"买扫帚成功""附魔成功"两处发这一条无内容的包；客户端收到后如果正开着
 * 背包界面，就调宿主公开的 {@code LimitedInventoryScreen#reinit()}（清空控件再跑 init）重建。</p>
 *
 * <p>与外卖员订单机那套一致：无字段用 {@code StreamCodec.unit}。</p>
 */
public record TonoHannaShopRefreshPayload() implements CustomPacketPayload {

    public static final Type<TonoHannaShopRefreshPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "tono_hanna_shop_refresh"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TonoHannaShopRefreshPayload> CODEC =
            StreamCodec.unit(new TonoHannaShopRefreshPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
