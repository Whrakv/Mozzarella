package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：提交本人的投票——所选角色 id 列表（应为 1 狼 + 1 警 + 1 中立 + 3 平民 = 6 个）。
 * 服务端 {@code com.mozzarella.vote.RoleVoteManager} 校验并计入本次会话。
 */
public record SubmitVotePayload(List<String> roleIds) implements CustomPacketPayload {

    public static final Type<SubmitVotePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "submit_vote"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SubmitVotePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SubmitVotePayload decode(RegistryFriendlyByteBuf buf) {
                    // 1.13.2.24：条目数必须夹住。原来直接 new ArrayList<>(n)，伪造一个小包把 n 写成
                    // 极大值就能让服务端按这个规模分配（OOM）。投票本来就只选 6 个，上限 64 绰绰有余。
                    int n = Math.max(0, Math.min(buf.readVarInt(), 64));
                    List<String> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(buf.readUtf());
                    }
                    return new SubmitVotePayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SubmitVotePayload payload) {
                    buf.writeVarInt(payload.roleIds().size());
                    for (String id : payload.roleIds()) {
                        buf.writeUtf(id);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
