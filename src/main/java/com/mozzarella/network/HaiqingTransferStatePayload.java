package com.mozzarella.network;

import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端 → 客户端：命运少女当前的【你有我有】转账设定。
 *
 * <p>背包界面的头像高亮全看这一份——<b>选中谁由服务端说了算</b>，客户端点头像只是提议，
 * 等这份回执到了才改高亮。服务端在每次改选、每次转账、开局清空时各推一份，另外每 20 tick
 * 兜一次同名单的补推（见 {@code HaiqingTransfer}）。</p>
 *
 * <ul>
 *   <li>{@code target}：当前转账对象；{@code null} = 还没选（那就不转账）。</li>
 *   <li>{@code amount}：每完成一个任务转出去多少金币。</li>
 *   <li>{@code transferred} / {@code threshold}：累计已转账次数 / 补发【命运的指引】所需的次数。</li>
 *   <li>{@code eligible}：<b>可转账目标名单</b>（只在线的杀手阵营玩家，不含她自己）。背包界面
 *       照着它摆头像——阵营映射只有服务端有全貌，客户端拿不到，所以名单必须由服务端下发；
 *       名单之外的人一律不显示。空名单是合法状态（场上还没有杀手阵营玩家），客户端要照常画界面。</li>
 * </ul>
 */
public record HaiqingTransferStatePayload(@Nullable UUID target, int amount, int transferred, int threshold,
        List<UUID> eligible) implements CustomPacketPayload {

    public HaiqingTransferStatePayload {
        // 空名单是合法状态，null 归一成空表，免得客户端到处判空
        eligible = eligible == null ? List.of() : List.copyOf(eligible);
    }

    public static final Type<HaiqingTransferStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing_transfer_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingTransferStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingTransferStatePayload decode(RegistryFriendlyByteBuf buf) {
                    UUID target = buf.readBoolean() ? buf.readUUID() : null;
                    int amount = buf.readVarInt();
                    int transferred = buf.readVarInt();
                    int threshold = buf.readVarInt();
                    // 名单：VarInt 长度 + 逐个 UUID（读写顺序必须与 encode 逐字对应）
                    int size = buf.readVarInt();
                    java.util.ArrayList<UUID> eligible = new java.util.ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        eligible.add(buf.readUUID());
                    }
                    return new HaiqingTransferStatePayload(target, amount, transferred, threshold, eligible);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingTransferStatePayload payload) {
                    boolean has = payload.target() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.target());
                    }
                    buf.writeVarInt(payload.amount());
                    buf.writeVarInt(payload.transferred());
                    buf.writeVarInt(payload.threshold());
                    buf.writeVarInt(payload.eligible().size());
                    for (UUID uuid : payload.eligible()) {
                        buf.writeUUID(uuid);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
