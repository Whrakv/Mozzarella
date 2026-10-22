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
 * 服务端 → 所有客户端：【魔法·互换】期间谁顶着谁的皮肤。
 *
 * <p>{@code players} 与 {@code skins} 一一对应：{@code players[i]} 这个人身上要画的是
 * {@code skins[i]} 那个人的皮肤。互换的两位各占一行，方向相反。</p>
 *
 * <p>必须<b>整份广播给所有人</b>：换皮判定跑在观察者自己的客户端上
 * （宿主的 {@code OnGettingPlayerSkin} 事件），服务端说了不算。空列表 = 谁也没换。</p>
 */
public record SaekiMiriaSkinPayload(List<UUID> players, List<UUID> skins) implements CustomPacketPayload {

    public static final Type<SaekiMiriaSkinPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "saeki_miria_skin"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaekiMiriaSkinPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SaekiMiriaSkinPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SaekiMiriaSkinPayload(readList(buf), readList(buf));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SaekiMiriaSkinPayload payload) {
                    writeList(buf, payload.players());
                    writeList(buf, payload.skins());
                }
            };

    private static List<UUID> readList(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<UUID> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(buf.readUUID());
        }
        return List.copyOf(out);
    }

    private static void writeList(RegistryFriendlyByteBuf buf, List<UUID> list) {
        buf.writeVarInt(list.size());
        for (UUID id : list) {
            buf.writeUUID(id);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
