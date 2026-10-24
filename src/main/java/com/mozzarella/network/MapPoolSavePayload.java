package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：关掉随机地图池界面时，把<b>没勾选</b>的地图 id 发回去（服务端再核一次 OP 权限）。
 */
public record MapPoolSavePayload(List<String> excluded) implements CustomPacketPayload {

    public static final Type<MapPoolSavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "map_pool_save"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapPoolSavePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MapPoolSavePayload decode(RegistryFriendlyByteBuf buf) {
                    int n = buf.readVarInt();
                    List<String> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(buf.readUtf());
                    }
                    return new MapPoolSavePayload(list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MapPoolSavePayload payload) {
                    buf.writeVarInt(payload.excluded().size());
                    payload.excluded().forEach(buf::writeUtf);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
