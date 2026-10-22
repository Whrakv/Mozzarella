package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：局外职业投票的当前战况。
 *
 * <p>候选名单本身不下发——客户端有同一份 {@code PollRoles}，只传票数、投票人数与"我投了谁"。
 * {@code open=true} 时弹出界面，{@code false} 时只刷新已打开的界面（别人投票时实时跳票数）。</p>
 *
 * <p>票数只带非零项：50 多个候选大多数时候是空的，没必要一条条发。</p>
 *
 * <p><b>{@code showCounts=false} 时票数一个都不发</b>，不是发了让客户端藏起来——藏在客户端等于
 * 没藏，抓个包就全看见了。</p>
 *
 * <p>1.14.0.0-alpha.1 起多带四项：{@code ended}（本轮投票是否已结束）、{@code myConfirmed}
 * （本人是否已确认、确认后不能再改）、{@code admin}（本人是不是投票管理员）、{@code voters}
 * （每个选项的投票玩家名，<b>只发给管理员</b>，其它人收到空表）。</p>
 */
public record RolePollSyncPayload(boolean open, boolean showCounts, int voters, List<String> myPicks,
                                  List<Entry> tallies, boolean ended, boolean myConfirmed, boolean admin,
                                  List<Voters> votersByKey) implements CustomPacketPayload {

    /** 一个候选的得票。 */
    public record Entry(String key, int count) {
    }

    /** 一个候选的投票玩家名（只发给投票管理员）。 */
    public record Voters(String key, List<String> names) {
    }

    public static final Type<RolePollSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "role_poll_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RolePollSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public RolePollSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    boolean open = buf.readBoolean();
                    boolean showCounts = buf.readBoolean();
                    int voters = buf.readVarInt();
                    int pickCount = buf.readVarInt();
                    List<String> picks = new ArrayList<>(pickCount);
                    for (int i = 0; i < pickCount; i++) {
                        picks.add(buf.readUtf());
                    }
                    int n = buf.readVarInt();
                    List<Entry> tallies = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        tallies.add(new Entry(buf.readUtf(), buf.readVarInt()));
                    }
                    boolean ended = buf.readBoolean();
                    boolean myConfirmed = buf.readBoolean();
                    boolean admin = buf.readBoolean();
                    int keyCount = buf.readVarInt();
                    List<Voters> votersByKey = new ArrayList<>(keyCount);
                    for (int i = 0; i < keyCount; i++) {
                        String key = buf.readUtf();
                        int nameCount = buf.readVarInt();
                        List<String> names = new ArrayList<>(nameCount);
                        for (int j = 0; j < nameCount; j++) {
                            names.add(buf.readUtf());
                        }
                        votersByKey.add(new Voters(key, names));
                    }
                    return new RolePollSyncPayload(open, showCounts, voters, picks, tallies,
                            ended, myConfirmed, admin, votersByKey);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RolePollSyncPayload payload) {
                    buf.writeBoolean(payload.open());
                    buf.writeBoolean(payload.showCounts());
                    buf.writeVarInt(payload.voters());
                    buf.writeVarInt(payload.myPicks().size());
                    for (String pick : payload.myPicks()) {
                        buf.writeUtf(pick);
                    }
                    buf.writeVarInt(payload.tallies().size());
                    for (Entry e : payload.tallies()) {
                        buf.writeUtf(e.key());
                        buf.writeVarInt(e.count());
                    }
                    buf.writeBoolean(payload.ended());
                    buf.writeBoolean(payload.myConfirmed());
                    buf.writeBoolean(payload.admin());
                    buf.writeVarInt(payload.votersByKey().size());
                    for (Voters v : payload.votersByKey()) {
                        buf.writeUtf(v.key());
                        buf.writeVarInt(v.names().size());
                        for (String name : v.names()) {
                            buf.writeUtf(name);
                        }
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
