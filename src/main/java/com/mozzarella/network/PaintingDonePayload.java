package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 玩家 → 服务端：这幅画画完了（第 171 项：16×16 的格子全部填满）。
 *
 * <p>只带方块坐标、<b>不带画面</b>：用户口径是"只做填满即完成，不保存画面"，
 * 所以服务端不需要知道画了什么；坐标用来复核"他还站在画板旁边、而且那确实还是画板"。</p>
 */
public record PaintingDonePayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<PaintingDonePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "painting_done"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaintingDonePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public PaintingDonePayload decode(RegistryFriendlyByteBuf buf) {
                    return new PaintingDonePayload(buf.readBlockPos());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, PaintingDonePayload payload) {
                    buf.writeBlockPos(payload.pos());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
