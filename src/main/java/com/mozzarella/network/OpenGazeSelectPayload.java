package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：让可可弹出【千里眼·凝视】的选人界面。
 *
 * <p>不带名单：千里眼的判定本来就在客户端本地做（谁在看照片、谁在看直播），
 * 服务端不掌握这份名单，界面直接用客户端缓存的结果即可。</p>
 */
public record OpenGazeSelectPayload() implements CustomPacketPayload {

    public static final OpenGazeSelectPayload INSTANCE = new OpenGazeSelectPayload();

    public static final Type<OpenGazeSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_gaze_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenGazeSelectPayload> CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
