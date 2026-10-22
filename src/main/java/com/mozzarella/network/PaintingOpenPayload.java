package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 玩家：打开「绘画」界面（第 171 项）。
 *
 * <p>画板用的是方块小镇（yuushya）的 {@code yuushya:easel} / {@code easel_with_canvas}，
 * 那两个方块是数据驱动的普通方块——<b>没有方块实体、也没有任何交互代码</b>，
 * 所以画到哪一步不可能存在方块里：整个绘画过程都活在客户端界面里，
 * 服务端只负责"允许你画"（本包）与"记一次完成"（{@link PaintingDonePayload}）。
 * 用户口径：<b>只做"填满即完成"，不保存画面</b>。</p>
 */
public record PaintingOpenPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<PaintingOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "painting_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaintingOpenPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public PaintingOpenPayload decode(RegistryFriendlyByteBuf buf) {
                    return new PaintingOpenPayload(buf.readBlockPos());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, PaintingOpenPayload payload) {
                    buf.writeBlockPos(payload.pos());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
