package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 二阶堂希罗本人：「上周目」的情报快照（B4）。
 *
 * <p>结构：{@code players} = 一串 {uuid / name / room / mods[]}（已经按房间号排好序）。
 * 用整块 NBT 传而不是拆成几个数组：条目数、修饰符个数都是可变的，NBT 最省事。</p>
 */
public record HiroPhonePayload(CompoundTag data) implements CustomPacketPayload {

    public static final Type<HiroPhonePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hiro_phone"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HiroPhonePayload> CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(HiroPhonePayload::new, HiroPhonePayload::data).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
