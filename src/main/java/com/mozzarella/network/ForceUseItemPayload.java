package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：命令收包的玩家<b>就地右键一次主手物品</b>，用于夏目安安【洗脑·使用物品】。
 *
 * <p>为什么必须绕到客户端：左轮、德林加、狙击枪这些枪械的命中判定<b>整个写在
 * {@code Item#use} 的客户端分支里</b>——客户端做射线检测，再发 {@code GunShootPayload} 把目标
 * 告诉服务端；服务端分支只做 {@code onUseGun} 校验，本身不开枪。所以服务端直接调
 * {@code gameMode.useItem} 只会走到什么都不做的那半边，表现为"强制他用枪却不开枪"。</p>
 *
 * <p>让被操控者的客户端走一遍原版的右键流程，等价于他自己按下了右键，枪械、刀、食物等
 * 一切物品都能正常生效，无需为每种武器单独适配。</p>
 */
public record ForceUseItemPayload() implements CustomPacketPayload {

    public static final ForceUseItemPayload INSTANCE = new ForceUseItemPayload();

    public static final Type<ForceUseItemPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "force_use_item"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ForceUseItemPayload> CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
