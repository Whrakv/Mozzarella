package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：提交局外职业投票（票数上限见 {@code RolePollManager#maxVotes()}）。
 *
 * <p>{@code confirm=false} 只存草稿（不计票、可随时再改）；{@code confirm=true} 表示玩家在确认弹窗里
 * 按了确认——票正式计入统计，此后不能再改。空列表 = 撤回本人的全部票（仅草稿状态可用）。</p>
 *
 * <p>服务端会净化：丢掉不存在的键、去重、截到上限个；投票管理员与投票已结束的情形会被拒绝。</p>
 */
public record SubmitRolePollPayload(List<String> keys, boolean confirm) implements CustomPacketPayload {

    public static final Type<SubmitRolePollPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "submit_role_poll"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SubmitRolePollPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SubmitRolePollPayload decode(RegistryFriendlyByteBuf buf) {
                    int n = Math.min(buf.readVarInt(), 64); // 防伪造客户端塞超长列表
                    List<String> keys = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        keys.add(buf.readUtf());
                    }
                    return new SubmitRolePollPayload(keys, buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SubmitRolePollPayload payload) {
                    buf.writeVarInt(payload.keys().size());
                    for (String key : payload.keys()) {
                        buf.writeUtf(key);
                    }
                    buf.writeBoolean(payload.confirm());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
