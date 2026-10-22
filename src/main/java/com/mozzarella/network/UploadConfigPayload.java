package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：配置界面保存后，把全部 {@code @ConfigSync} 字段上传给服务端。
 * {@code content} 与宿主 {@code SyncConfigPayload} 的 content 同一线格式——
 * {@code ConfigClassHandler.SyncInfo} 列表的 gson JSON。服务端校验 OP 权限后
 * 应用 + 存盘 + {@code syncToClient(server)} 广播给所有在线玩家，
 * 见 {@code com.mozzarella.config.MozzarellaConfigSync}。
 */
public record UploadConfigPayload(String content) implements CustomPacketPayload {

    public static final Type<UploadConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "upload_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UploadConfigPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public UploadConfigPayload decode(RegistryFriendlyByteBuf buf) {
                    return new UploadConfigPayload(buf.readUtf());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, UploadConfigPayload payload) {
                    buf.writeUtf(payload.content());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
