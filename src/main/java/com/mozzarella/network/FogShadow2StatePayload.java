package com.mozzarella.network;

import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：雾影·改这一伙人当前的样子。
 *
 * <p>三件事都得<b>在观察者自己的客户端上</b>判定，所以必须整份广播：</p>
 * <ul>
 *   <li>{@code manifestShadows} / {@code manifestTargets} 一一对应：某个雾影正在对谁显露本相。
 *       只有那个目标看得见黑色本相，别人眼里他还是普通玩家。</li>
 *   <li>{@code afterimages}：谁是残像。除了雾影一伙，别人一概看不见——
 *       除非 {@code afterimagesVisible}（雾影正在显形，残像一并现身）。</li>
 *   <li>{@code disguiseShadows} / {@code disguiseSkins}：散形之后雾影顶着谁的皮。</li>
 * </ul>
 */
public record FogShadow2StatePayload(List<UUID> manifestShadows, List<UUID> manifestTargets,
                                     List<UUID> afterimages, boolean afterimagesVisible,
                                     List<UUID> disguiseShadows, List<UUID> disguiseSkins)
        implements CustomPacketPayload {

    public static final Type<FogShadow2StatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog_shadow2_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FogShadow2StatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FogShadow2StatePayload decode(RegistryFriendlyByteBuf buf) {
                    List<UUID> a = readList(buf);
                    List<UUID> b = readList(buf);
                    List<UUID> c = readList(buf);
                    boolean visible = buf.readBoolean();
                    List<UUID> d = readList(buf);
                    List<UUID> e = readList(buf);
                    return new FogShadow2StatePayload(a, b, c, visible, d, e);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FogShadow2StatePayload payload) {
                    writeList(buf, payload.manifestShadows());
                    writeList(buf, payload.manifestTargets());
                    writeList(buf, payload.afterimages());
                    buf.writeBoolean(payload.afterimagesVisible());
                    writeList(buf, payload.disguiseShadows());
                    writeList(buf, payload.disguiseSkins());
                }
            };

    private static List<UUID> readList(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<UUID> out = new java.util.ArrayList<>(n);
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
