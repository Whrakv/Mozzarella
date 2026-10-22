package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：命运少女右键【命运的指引】后，把<b>可以邀请的杀手名单</b>推给她开选择窗口。
 *
 * <p>名单由服务端算（宿主 {@code isKillerTeam}：杀手阵营 + 杀手方中立、存活、非自己），
 * 客户端只负责画和点；点完回 {@link HaiqingGuidanceSelectPayload}，服务端还会再校验一遍。</p>
 */
public record OpenHaiqingGuidanceSelectPayload(List<Entry> candidates) implements CustomPacketPayload {

    /** 候选条目：UUID + 显示名。 */
    public record Entry(UUID uuid, String name) {
    }

    public static final Type<OpenHaiqingGuidanceSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "open_haiqing_guidance_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenHaiqingGuidanceSelectPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OpenHaiqingGuidanceSelectPayload decode(RegistryFriendlyByteBuf buf) {
                    int size = buf.readVarInt();
                    List<Entry> list = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        list.add(new Entry(buf.readUUID(), buf.readUtf(32)));
                    }
                    return new OpenHaiqingGuidanceSelectPayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenHaiqingGuidanceSelectPayload payload) {
                    buf.writeVarInt(payload.candidates().size());
                    for (Entry e : payload.candidates()) {
                        buf.writeUUID(e.uuid());
                        buf.writeUtf(e.name(), 32);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
