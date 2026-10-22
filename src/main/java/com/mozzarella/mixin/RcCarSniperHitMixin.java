package com.mozzarella.mixin;

import com.mozzarella.entity.RcCarEntity;

import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第 169 项：狙击枪那一枪打在【摄影车】上时把车拆掉。
 *
 * <p>狙击枪不发 {@code GunShootPayload} 而是自己那条 {@code SniperShootPayload}
 * （跟【假玩家】那边同一个坑，见 {@code FakerDummySniperHitMixin}），所以这里单开一条；
 * 只管 {@code SHOOT} 那一档，装/卸瞄准镜与上膛不碰。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.SniperShootPayload$Receiver", remap = false)
public class RcCarSniperHitMixin {

    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/SniperShootPayload;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), remap = false)
    private void mozzarella$snipeRcCar(SniperShootPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        if (payload.action() != SniperShootPayload.Action.SHOOT) {
            return;
        }
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        Entity reported = player.serverLevel().getEntity(payload.targetOrShooterId());
        // 车上的人除外（第 169 项：骑在车上左键不该自毁）
        if (reported instanceof RcCarEntity car && !car.isRemoved() && !car.isRiddenBy(player)) {
            // 不 cancel：让宿主照常把这一枪走完（枪声/开镜状态），只是它不认得小车
            car.destroyCar();
        }
    }
}
