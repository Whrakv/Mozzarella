package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：本局地图上的**画板坐标**（第 210 项，用户 10/1）。
 *
 * <p>用来做"任务点直觉透视"：画板是方块小镇的普通方块、不实现宿主的任务点接口，
 * 宿主那套扫描永远不会把它登记成任务点，所以坐标由我们自己扫、自己发。
 * 客户端收到后只在"开着任务透视 + 手上有绘画任务"时把它们画成穿墙线框。</p>
 */
public record PaintingEaselPayload(List<BlockPos> easels) implements CustomPacketPayload {

    public static final Type<PaintingEaselPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "painting_easels"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaintingEaselPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public PaintingEaselPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    List<BlockPos> list = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        list.add(buf.readBlockPos());
                    }
                    return new PaintingEaselPayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, PaintingEaselPayload payload) {
                    buf.writeVarInt(payload.easels().size());
                    for (BlockPos pos : payload.easels()) {
                        buf.writeBlockPos(pos);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
