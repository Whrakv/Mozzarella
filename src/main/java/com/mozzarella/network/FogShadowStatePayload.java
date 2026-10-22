package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 所有客户端：某个雾影当前的形态。
 *
 * <ul>
 *   <li>{@code active = false}：这人不是雾影了（死亡 / 换职业 / 对局结束），从客户端表里删掉；</li>
 *   <li>{@code active = true, manifest = false}：<b>隐匿</b>——别人看不见他、打不到他；</li>
 *   <li>{@code active = true, manifest = true}：<b>显形</b>——现出身形，这几秒是唯一能打到他的窗口。</li>
 * </ul>
 *
 * <p>必须广播给<b>所有人</b>：隐形判定 {@code Entity#isInvisible} 与刀枪射线都跑在观察者自己的客户端上，
 * 而原版 MobEffect 只同步给持有者本人——宿主的亡魂刺客为此专门写了 {@code WraithDimensionEffectSync}
 * 做广播，这里同理。堕化犹大的 {@code JudasShadowStatePayload} 也是一样的处理。</p>
 *
 * <p>{@code skinVariant} 是本次显形抽到的皮肤彩蛋（0 = 纯黑本相），皮肤同样是在观察者客户端上取的。</p>
 */
public record FogShadowStatePayload(UUID player, boolean active, boolean manifest, int skinVariant)
        implements CustomPacketPayload {

    public static final Type<FogShadowStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog_shadow_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FogShadowStatePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public FogShadowStatePayload decode(RegistryFriendlyByteBuf buf) {
                    return new FogShadowStatePayload(buf.readUUID(), buf.readBoolean(), buf.readBoolean(),
                            buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, FogShadowStatePayload payload) {
                    buf.writeUUID(payload.player());
                    buf.writeBoolean(payload.active());
                    buf.writeBoolean(payload.manifest());
                    buf.writeVarInt(payload.skinVariant());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
