package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：我"目击"到了某个人的尸体，或者（希罗本人）目击到某个人还活着。
 *
 * <p>为什么这条判定放在客户端：{@code 目击}本身是<b>看</b>这个动作，而"看见了什么"只有渲染侧知道。
 * 更关键的是宿主**亡语杀手**那具假尸体是<b>客户端临时造的</b>
 * （{@code InsaneKillerRenderMixin} 里 new 出来的 {@code PlayerBodyEntity}，服务端根本不知道它存在，
 * 见 {@code MiriaCorpseSkinMixin} 的注释）——服务端扫描实体永远扫不到它。走客户端上报，
 * 真尸体、葬仪的假尸体、亡语杀手的假尸体三条路一次覆盖。</p>
 *
 * <p>服务端收到后仍然要自己判权限（上报者是不是杀手阵营等），客户端只是"我看见了这个"。</p>
 *
 * @param target 尸体主人的 UUID（{@code alive=false}）或那位活人的 UUID（{@code alive=true}）
 * @param alive  true = 目击到这个人还活着（只有希罗本人这条会清掉骷髅头）
 */
public record HiroSightPayload(UUID target, boolean alive) implements CustomPacketPayload {

    public static final Type<HiroSightPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hiro_sight"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HiroSightPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HiroSightPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HiroSightPayload(buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HiroSightPayload payload) {
                    buf.writeUUID(payload.target());
                    buf.writeBoolean(payload.alive());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
