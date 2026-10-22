package com.mozzarella.network;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端（只发外卖员本人）：有一笔订单正等他表态（需求 5，接单界面用），
 * 客户端据此弹出接单界面（{@code com.mozzarella.client.MeituanOrderRequestScreen}）。
 *
 * <p>{@code customer} = 这笔请求的<b>顾客 UUID</b>，即请求的唯一标识（服务端
 * {@code MeituanOrders.PENDING} 以顾客 UUID 为键）。界面把它存下来，点「接单 / 拒单」时原样
 * 放进 {@link MeituanOrderDecisionPayload} 回给服务端，服务端据此认账——<b>为什么标识必须随包
 * 下发</b>：不带标识时服务端只能按"当前 pendingFor 那笔"认账，而那依赖"界面显示的最新一笔 =
 * 服务端最新一笔"这个不变式；一旦给同一外卖员重推旧请求（接/拒掉一笔后把剩余那笔重新推上界面
 * 就走这条路），界面显示与服务端认定就会错位，接错单、退错钱。</p>
 *
 * <p>{@code customerName} = 下单玩家名；{@code price} = 顾客<b>实付</b>金额（已打折）；
 * {@code kind} = 订单种类，取 {@code MeituanOrders.Kind} 的 {@code ordinal()}
 * （0 商店货 / 1 食物 / 2 饮品），客户端只用它选文案，不参与任何判定。</p>
 *
 * <p>{@code active}：请求<b>还有效</b>（弹窗）/ 已结束（关窗）。之所以要这一位，是因为界面一旦
 * 弹出，请求可能被<b>别的途径</b>结束——外卖员用原备选操作右键接了单、潜行右键拒了单，或者
 * 30 秒没表态被 {@code tickPending} 自动接单（见 {@code MeituanOrders.PENDING_TIMEOUT_TICKS}）。
 * 不通知的话界面会停在一笔早已失效的请求上，点按钮也毫无反应。为省一个包类型，这里用同一种
 * payload 的 {@code active=false} 表示"关窗"，此时 {@code customer} 用 {@link #NO_REQUEST}
 * 占位（关窗包里没有真实请求可指），其余字段无意义。</p>
 */
public record MeituanOrderRequestPayload(UUID customer, String customerName, int price, byte kind,
        boolean active) implements CustomPacketPayload {

    /** {@code active=false}（关窗）时的占位请求标识：关窗包里没有真实请求可指。 */
    public static final UUID NO_REQUEST = new UUID(0L, 0L);

    public static final Type<MeituanOrderRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_order_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeituanOrderRequestPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public MeituanOrderRequestPayload decode(RegistryFriendlyByteBuf buf) {
                    // 顺序必须与 encode 逐字对应：customer(UUID) → customerName → price → kind → active
                    return new MeituanOrderRequestPayload(buf.readUUID(), buf.readUtf(), buf.readVarInt(),
                            buf.readByte(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, MeituanOrderRequestPayload payload) {
                    buf.writeUUID(payload.customer());
                    buf.writeUtf(payload.customerName());
                    buf.writeVarInt(payload.price());
                    buf.writeByte(payload.kind());
                    buf.writeBoolean(payload.active());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
