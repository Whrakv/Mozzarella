package com.mozzarella.network;

import com.mozzarella.MozzarellaMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C 空包：服务端命令 {@code /mzrl:config} 让目标玩家的客户端弹出职业配置界面。
 *
 * <p>为什么走服务端命令 + 弹屏包，而不是客户端命令：Fabric 里客户端命令与服务端命令<b>共用同一根
 * literal 会冲突</b>（服务端的 {@code mozzarella} 根会盖掉客户端的 {@code config} 子命令，
 * 表现为不补全、显示无效指令）。改为统一的服务端 {@code /mozzarella} 命令 + 此弹屏包后，
 * 命令树单根无冲突。做法与宿主"服务端命令→S2C 包→客户端开屏"（如 {@code RoleEnableInfoPacket.openUI}）一致。</p>
 */
public record OpenConfigScreenPayload() implements CustomPacketPayload {

    public static final Type<OpenConfigScreenPayload> ID = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "open_config_screen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenConfigScreenPayload> CODEC =
            StreamCodec.unit(new OpenConfigScreenPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
