package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：外卖员在接单界面（{@code MeituanOrderRequestScreen}）上的表态。
 *
 * <p>{@code customer} = 界面显示的那笔请求的<b>顾客 UUID</b>，即请求的唯一标识
 * （服务端 {@code MeituanOrders.PENDING} 以顾客 UUID 为键，见 {@link MeituanOrderRequestPayload}）。
 * {@code accept=true} = 接单，{@code false} = 拒单。</p>
 *
 * <p><b>为什么现在必须带标识</b>：不带标识时，服务端只能按"当前 {@code pendingFor} 那笔"认账，
 * 也就是把"界面显示的最新一笔 = 服务端最新那一笔"当成不变式。该不变式在"重推旧请求"出现后不再
 * 稳固——接/拒掉一笔后若还挂着别的请求，服务端会把<b>更旧</b>的剩余那笔重新推上界面，屏幕上的
 * 内容与"最新"之间再无稳定对应（重推、送达乱序、界面被 Esc 关掉后重开都会错位），会接错单、
 * 退错钱。带上标识后服务端按标识定位请求，界面显示哪笔就处理哪笔，不再依赖顺序假设。</p>
 *
 * <p>服务端收到后走<b>已有的</b> {@code MeituanOrders.acceptPending(sp, p)} /
 * {@code rejectPending(sp, p)}——"这笔请求是否还在""顾客是否还在场""拒单退款与失去职业操守"
 * 这些语义与校验都在那两个方法里，这里不复制一遍，只做"是不是外卖员"的兜底
 * （网络包可能被直接伪造）与"标识对应的请求还在不在"的查找。</p>
 */
public record MeituanOrderDecisionPayload(UUID customer, boolean accept) implements CustomPacketPayload {

    public static final Type<MeituanOrderDecisionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_order_decision"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeituanOrderDecisionPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MeituanOrderDecisionPayload decode(RegistryFriendlyByteBuf buf) {
                    // 顺序必须与 encode 逐字对应：customer(UUID) → accept
                    return new MeituanOrderDecisionPayload(buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MeituanOrderDecisionPayload payload) {
                    buf.writeUUID(payload.customer());
                    buf.writeBoolean(payload.accept());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
