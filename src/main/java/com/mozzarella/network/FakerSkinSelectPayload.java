package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端 → 服务端：伪造家在<b>背包界面</b>里点了谁的头像，想让下一具假人顶他的脸。
 *
 * <p>只是提议——服务端 {@code FakerDummyManager.onSkinPreference} 记下之后回一份
 * {@link FakerSkinStatePayload} 当回执。{@code target} 为 {@code null}，或者点的正是
 * <b>当前已选中的那个人</b>，都表示<b>取消</b>（退回随机）。</p>
 *
 * <p>选的时候<b>不查存活</b>：伪造家很可能提前几分钟就想好了顶谁的脸。真到放假人那一刻
 * 由服务端复核，人不合格（出局/掉线）就退回随机，绝不让技能白废一次。</p>
 */
public record FakerSkinSelectPayload(@Nullable UUID target) implements CustomPacketPayload {

    public static final Type<FakerSkinSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_skin_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FakerSkinSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FakerSkinSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    return new FakerSkinSelectPayload(buf.readBoolean() ? buf.readUUID() : null);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FakerSkinSelectPayload payload) {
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
