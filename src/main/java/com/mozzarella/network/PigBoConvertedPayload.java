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
 * 当前一局被转化的玩家名单；全量同步以支持中途加入和开局清理。
 *
 * <p>三个名单：{@code players} 全部被转化者；{@code kobePlayers} 抽到科比彩蛋的；
 * {@code penaltyPlayers} 好人阵营持鞭转化的（击杀时仍吃小脑惩罚，客户端换 Zuri 皮肤区分）。</p>
 */
public record PigBoConvertedPayload(List<UUID> players, List<UUID> kobePlayers,
        List<UUID> penaltyPlayers) implements CustomPacketPayload {
    public static final Type<PigBoConvertedPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo_converted"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigBoConvertedPayload> CODEC = new StreamCodec<>() {
        @Override
        public PigBoConvertedPayload decode(RegistryFriendlyByteBuf buf) {
            // 逐个读出，顺序必须与 encode 一致，别写成嵌套调用。
            List<UUID> converted = readIds(buf);
            List<UUID> kobe = readIds(buf);
            List<UUID> penalty = readIds(buf);
            return new PigBoConvertedPayload(converted, kobe, penalty);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, PigBoConvertedPayload payload) {
            writeIds(buf, payload.players());
            writeIds(buf, payload.kobePlayers());
            writeIds(buf, payload.penaltyPlayers());
        }
    };

    private static List<UUID> readIds(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<UUID> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) ids.add(buf.readUUID());
        return List.copyOf(ids);
    }

    private static void writeIds(RegistryFriendlyByteBuf buf, List<UUID> ids) {
        buf.writeVarInt(ids.size());
        for (UUID id : ids) buf.writeUUID(id);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
