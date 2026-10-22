package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端 → 服务端：夏目安安在选人窗口里的选择结果。
 * <ul>
 *   <li>{@code mode}：0=使用物品，1=切换物品，2=瞄准；</li>
 *   <li>{@code targetA}：使用物品/切换物品的目标；瞄准的"转向者"；</li>
 *   <li>{@code targetB}：仅瞄准用——朝向目标；其余为 {@code null}；</li>
 *   <li>{@code slot}：仅切换物品用——目标要切到的物品栏格（0-8）。</li>
 * </ul>
 */
public record BrainwashSelectPayload(int mode, UUID targetA, @Nullable UUID targetB, int slot)
        implements CustomPacketPayload {

    public static final Type<BrainwashSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "brainwash_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BrainwashSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public BrainwashSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    int mode = buf.readByte();
                    UUID a = buf.readUUID();
                    UUID b = buf.readBoolean() ? buf.readUUID() : null;
                    int slot = buf.readVarInt();
                    return new BrainwashSelectPayload(mode, a, b, slot);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, BrainwashSelectPayload payload) {
                    buf.writeByte(payload.mode());
                    buf.writeUUID(payload.targetA());
                    boolean hasB = payload.targetB() != null;
                    buf.writeBoolean(hasB);
                    if (hasB) {
                        buf.writeUUID(payload.targetB());
                    }
                    buf.writeVarInt(payload.slot());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
