package com.mozzarella.mixin;

import com.mozzarella.role.PigBoNeck;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 波奇【辘轳首·伸长】：开枪打中伸出去的头 = 打中本人。
 *
 * <p>宿主收到 {@code GunShootPayload} 后用 {@code target.distanceToSqr(shooter) < 30 * 30} 核对距离，
 * 量的是<b>身体</b>。头伸出去以后，身体可能远在 30 格外，这一枪就被作废了。
 * 这里把那一句换成"身体与头两者中较近的那个"，其余（枪声、扣弹、冷却、击杀、误杀惩罚）全照宿主原样走。
 * 客户端那头"射线擦到头就判成打中本人"在 {@code client/PigBoNeckTargeting}。</p>
 *
 * <p>只替换目标是 {@code ServerPlayer} 的那一处（字节码里另两处是训练假人与傀儡本体，类型不同、不受影响）。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.GunShootPayload$Receiver", remap = false)
public abstract class PigBoNeckGunReachMixin {
    @Redirect(method = "receive(Lio/wifi/starrailexpress/network/original/GunShootPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D",
                    remap = true),
            require = 1)
    private double mozzarella$neckReach(ServerPlayer target, Entity shooter) {
        double original = target.distanceToSqr(shooter);
        double reach = PigBoNeck.reachDistance(target, shooter, Math.sqrt(original));
        return Math.min(original, reach * reach);
    }
}
