package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端 → 服务端：命运少女在<b>背包界面</b>里点了谁的头像，想把他定为【你有我有】的转账对象。
 *
 * <p>只是提议——认不认、算选中还是取消，全在服务端（{@code HaiqingTransfer.select}）；
 * 它会回一份 {@link HaiqingTransferStatePayload} 当回执。</p>
 *
 * <p>{@code target} 为 {@code null}，或者点的正是<b>当前已选中的那个人</b>，都表示<b>取消选择</b>
 * ——目标置空，此后完成任务不再转账。</p>
 */
public record HaiqingTransferPayload(@Nullable UUID target) implements CustomPacketPayload {

    public static final Type<HaiqingTransferPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing_transfer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingTransferPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingTransferPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HaiqingTransferPayload(buf.readBoolean() ? buf.readUUID() : null);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingTransferPayload payload) {
                    boolean has = payload.target() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.target());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
