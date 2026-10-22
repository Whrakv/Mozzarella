package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端 → 客户端：古怪神探当前的转账设定。
 *
 * <p>背包界面那一排头像要靠它知道<b>此刻选中的是谁</b>、以及觉醒进度画到哪儿。
 * 服务端在每次改选、每次转账、开局清空时各推一份——<b>选中谁由服务端说了算</b>，
 * 客户端点完只是提议，等这份回执到了才改高亮。</p>
 *
 * <ul>
 *   <li>{@code target}：当前收款人；{@code null} = 还没选（那就不转账）。</li>
 *   <li>{@code amount}：每做完一个任务转出去多少。</li>
 *   <li>{@code donated} / {@code threshold}：累计已转 / 觉醒门槛。</li>
 * </ul>
 */
public record FannyDonateStatePayload(@Nullable UUID target, int amount, int donated, int threshold)
        implements CustomPacketPayload {

    public static final Type<FannyDonateStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fanny_donate_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FannyDonateStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FannyDonateStatePayload decode(RegistryFriendlyByteBuf buf) {
                    UUID target = buf.readBoolean() ? buf.readUUID() : null;
                    return new FannyDonateStatePayload(target, buf.readVarInt(), buf.readVarInt(),
                            buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FannyDonateStatePayload payload) {
                    boolean has = payload.target() != null;
                    buf.writeBoolean(has);
                    if (has) {
                        buf.writeUUID(payload.target());
                    }
                    buf.writeVarInt(payload.amount());
                    buf.writeVarInt(payload.donated());
                    buf.writeVarInt(payload.threshold());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
