package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端 → 服务端：古怪神探在<b>背包界面</b>里点了谁的头像，想把他定为【慷慨解囊】的收款人。
 *
 * <p>只是提议——认不认、算选中还是取消，全在服务端
 * （{@code FannyDonation.select}）；它会回一份 {@link FannyDonateStatePayload} 当回执。</p>
 *
 * <p>{@code target} 为 {@code null}，或者点的正是<b>当前已选中的那个人</b>，都表示<b>取消选择</b>
 * ——收款人置空，此后做任务不再转账。</p>
 */
public record FannyDonatePayload(@Nullable UUID target) implements CustomPacketPayload {

    public static final Type<FannyDonatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fanny_donate"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FannyDonatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FannyDonatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FannyDonatePayload(buf.readBoolean() ? buf.readUUID() : null);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FannyDonatePayload payload) {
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
