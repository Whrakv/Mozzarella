package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 互换双方：【魔法·互换】期间的锁定状态（Bug 修复 143 + 1.13.0.6 永久位）。
 *
 * <p>互换进行中，<b>发起方（原米莉亚，{@code miria}）</b>的技能对他人不可用——
 * 只有被互换的那位（{@code partner}，此刻是"新的米莉亚"）按技能键才能提前收场。
 * 客户端自己判不了这个条件（换皮/换职对双方是对称的），所以由服务端在互换<b>成立</b>
 * 时发 {@code active = true}、在<b>每一次收尾</b>（自然到期换回 / 被换方提前结束 /
 * 一方死亡或掉线定格永久）发 {@code active = false}。</p>
 *
 * <p>1.13.0.6：新米莉亚<b>蹲下 + 技能键永久锁定</b>后（{@code LOCKED_FOREVER}），
 * 技能名应显示为「——」而非「互换」——{@code permanent = true} 专门标这个状态，
 * 双方各收一份，客户端拿自己的 UUID 比对即可判定。</p>
 *
 * <p>双方各自收到<b>同一份</b>：客户端拿 {@code miria} 与自己的 UUID 比对，
 * 相同才算"我是发起方"，技能名才改显示「暂无法使用」（现文案「——」）。</p>
 */
public record SaekiMiriaLockPayload(UUID miria, UUID partner, boolean active, boolean permanent)
        implements CustomPacketPayload {

    public static final Type<SaekiMiriaLockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "saeki_miria_lock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaekiMiriaLockPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SaekiMiriaLockPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SaekiMiriaLockPayload(buf.readUUID(), buf.readUUID(), buf.readBoolean(),
                            buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SaekiMiriaLockPayload payload) {
                    buf.writeUUID(payload.miria());
                    buf.writeUUID(payload.partner());
                    buf.writeBoolean(payload.active());
                    buf.writeBoolean(payload.permanent());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
