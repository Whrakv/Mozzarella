package com.mozzarella.role.vileta;

import java.util.UUID;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → <b>所有客户端</b>：<厄运缭绕> 的同步。
 *
 * <p>为什么发给所有人而不是只发受影响的人：<厄运缭绕> 有三条"别人也能看到/也需要知道"的表现——
 * ①所有玩家眼中，半径 5 格内的受厄运者是深紫高亮（维蕾塔本人除外）；
 * ②受厄运者自己要压视距（客户端改本地视距）与显示移速下降；
 * ③受厄运者的客户端要按 {@code designationCount} 显示"已被指定 N / 2 次"。
 * 所以这份状态必须广播，客户端各算各的。</p>
 *
 * @param player           受厄运者的 UUID
 * @param ticks            剩余刻数（{@code CLEAR} 时为 0）
 * @param action           {@link #SYNC} / {@link #CLEAR}
 * @param designationCount 这名玩家单局内已被「迷魇水晶」指定的次数（0~2）
 */
public record ViletaCursePayload(UUID player, int ticks, int action, int designationCount)
        implements CustomPacketPayload {

    /** 施加/刷新厄运缭绕。 */
    public static final int SYNC = 0;
    /** 解除厄运缭绕（含正常结束与【迷魇缚茧】里的强行解除）。 */
    public static final int CLEAR = 1;
    /** 占位 UUID（清空全场时用）。 */
    public static final UUID NONE = new UUID(0, 0);

    public static final Type<ViletaCursePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("mozzarella", "vileta_curse"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ViletaCursePayload> CODEC = new StreamCodec<>() {
        @Override
        public ViletaCursePayload decode(RegistryFriendlyByteBuf b) {
            return new ViletaCursePayload(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf b, ViletaCursePayload p) {
            b.writeUUID(p.player);
            b.writeVarInt(p.ticks);
            b.writeVarInt(p.action);
            b.writeVarInt(p.designationCount);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
