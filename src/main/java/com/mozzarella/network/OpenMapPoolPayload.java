package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：打开随机地图池的勾选界面（{@code /mzrl:mappool}，见 {@code map/RandomMapPool}）。
 *
 * <p>{@code display} 是宿主地图配置里的显示名（翻译键，客户端自己翻译；没配就是空串）。
 * {@code hostReason} 说明宿主自己的规则会不会把这张图排除在随机之外，只用来提示。</p>
 */
public record OpenMapPoolPayload(List<Entry> entries) implements CustomPacketPayload {

    public static final int HOST_OK = 0;
    /** 没列入宿主地图配置，且宿主不允许随机到配置外的地图。 */
    public static final int HOST_NOT_IN_CONFIG = 1;
    /** 宿主地图配置里 canSelect = false。 */
    public static final int HOST_DISABLED = 2;

    public record Entry(String id, String display, boolean included, int hostReason, int minCount, int maxCount) {
    }

    public static final Type<OpenMapPoolPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_map_pool"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMapPoolPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public OpenMapPoolPayload decode(RegistryFriendlyByteBuf buf) {
                    int n = buf.readVarInt();
                    List<Entry> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(new Entry(buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(),
                                buf.readInt(), buf.readInt()));
                    }
                    return new OpenMapPoolPayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenMapPoolPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (Entry e : payload.entries()) {
                        buf.writeUtf(e.id());
                        buf.writeUtf(e.display());
                        buf.writeBoolean(e.included());
                        buf.writeVarInt(e.hostReason());
                        buf.writeInt(e.minCount());
                        buf.writeInt(e.maxCount());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
