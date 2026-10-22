package com.mozzarella.network;

import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端（全服）：当前【命运创伤】的整份快照。
 * 任何增删、以及"提示延迟到点 / 激活态翻转"都推一份；对局开始 / 结束推空列表，客户端据此清空（防跨局残留）。
 *
 * <p>1.13.2 起这份快照从"只有一个名单"扩成三个字段。之所以都塞在同一个包里、不另开新包：
 * 它们本来就在同一次状态变化里一起变，拆成两个包只会多一次"先到后到"的不一致窗口
 * （横幅已经挂上了、高亮却还没跟上，或者反过来）。</p>
 *
 * @param traumatized 处于创伤中的玩家（杀手的直觉高亮读这一份）
 * @param notified    <b>已经过了 {@code haiqingTraumaNotifySeconds} 提示延迟</b>的创伤者（它的子集）。
 *                    顶部常驻横幅只认这一份名单：提示延迟是服务端按 tick 数的，
 *                    客户端自己数会在中途加入 / 掉线重连时对不上。
 * @param active      创伤是否<b>激活</b>（场上没有命运少女以外的杀手 → 创伤者理智被锁定）。
 *                    这是全服一份的场面状态而不是每人一份，所以放在包级字段上。
 */
public record HaiqingTraumaSyncPayload(List<UUID> traumatized, List<UUID> notified, boolean active)
        implements CustomPacketPayload {

    public static final Type<HaiqingTraumaSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing_trauma_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HaiqingTraumaSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HaiqingTraumaSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    // 解码顺序必须与 encode 逐字对应：两个名单（各自 VarInt 长度 + UUID）+ 一个布尔
                    java.util.ArrayList<UUID> traumatized = readUuids(buf);
                    java.util.ArrayList<UUID> notified = readUuids(buf);
                    return new HaiqingTraumaSyncPayload(traumatized, notified, buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HaiqingTraumaSyncPayload payload) {
                    writeUuids(buf, payload.traumatized());
                    writeUuids(buf, payload.notified());
                    buf.writeBoolean(payload.active());
                }
            };

    /** 读一段"VarInt 长度 + 若干 UUID"的名单（两个名单共用同一套写法，免得成对改漏一处）。 */
    private static java.util.ArrayList<UUID> readUuids(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        java.util.ArrayList<UUID> list = new java.util.ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(buf.readUUID());
        }
        return list;
    }

    /** 写一段"VarInt 长度 + 若干 UUID"的名单。 */
    private static void writeUuids(RegistryFriendlyByteBuf buf, List<UUID> list) {
        buf.writeVarInt(list.size());
        for (UUID uuid : list) {
            buf.writeUUID(uuid);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
