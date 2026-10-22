package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：命运少女的刀当前是否被"杀手队友还太多"锁住。
 *
 * <p>只发给<b>本人</b>，用来把她自己手里的刀染红（见 {@code HaiqingKnifeLockTracker}）。
 * 客户端自己数不了这个：其他人的职业未必同步到客户端，而这个判定必须准——
 * 所以由服务端每 10 tick 复核一次，状态变了才发包。</p>
 *
 * <p>{@code teammates} 是当前还活着的、有击杀能力的杀手队友数，纯粹给提示文案用。</p>
 */
public record HaiqingKnifeLockPayload(boolean locked, int teammates) implements CustomPacketPayload {

    public static final Type<HaiqingKnifeLockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing_knife_lock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingKnifeLockPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingKnifeLockPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HaiqingKnifeLockPayload(buf.readBoolean(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingKnifeLockPayload payload) {
                    buf.writeBoolean(payload.locked());
                    buf.writeVarInt(payload.teammates());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
