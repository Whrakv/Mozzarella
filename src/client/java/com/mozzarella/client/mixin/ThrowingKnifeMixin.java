package com.mozzarella.client.mixin;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.noellesroles.content.item.ThrowingKnife;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 飞刀右键未命中不丢出：拦截 {@link ThrowingKnife#releaseUsing} 里发往服务端的 {@code TryThrowItemPacket}
 * （丢刀），只放行 {@code KnifeStabPayload}（贴身刺杀）。整合自 Koishi 附属模组，效果不变。
 *
 * <p>{@code releaseUsing} 在客户端发包，故为客户端 mixin。</p>
 */
@Mixin(ThrowingKnife.class)
public class ThrowingKnifeMixin {

    @Redirect(method = "releaseUsing",
            at = @At(value = "INVOKE",
                    target = "Lnet/fabricmc/fabric/api/client/networking/v1/ClientPlayNetworking;"
                            + "send(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private static void mozzarella$cancelThrow(CustomPacketPayload payload) {
        // 仅放过 KnifeStabPayload（刺杀），拦截 TryThrowItemPacket（丢出）
        if (!payload.getClass().getSimpleName().equals("TryThrowItemPacket")) {
            ClientPlayNetworking.send(payload);
        }
    }
}
