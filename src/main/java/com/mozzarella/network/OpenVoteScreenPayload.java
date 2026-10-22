package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：打开角色投票窗口，携带四栏（狼/警/中立/平民）的可投角色 id 列表。
 *
 * <p>只传 {@code (栏目, 角色id)}——客户端用本地同一份 {@code TMMRoles.ROLES} 解析名称/颜色，无需重复下发。
 * 见 {@code docs/投票系统.md}。</p>
 */
public record OpenVoteScreenPayload(List<Entry> options) implements CustomPacketPayload {

    /** 栏目编号，与 {@code com.mozzarella.vote.VoteCategory} 的 ordinal 对应。 */
    public record Entry(int category, String roleId) {
    }

    public static final Type<OpenVoteScreenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_vote_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenVoteScreenPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OpenVoteScreenPayload decode(RegistryFriendlyByteBuf buf) {
                    int n = buf.readVarInt();
                    List<Entry> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        int cat = buf.readByte();
                        String id = buf.readUtf();
                        list.add(new Entry(cat, id));
                    }
                    return new OpenVoteScreenPayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenVoteScreenPayload payload) {
                    buf.writeVarInt(payload.options().size());
                    for (Entry e : payload.options()) {
                        buf.writeByte(e.category());
                        buf.writeUtf(e.roleId());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
