package com.mozzarella.mixin;

import com.mozzarella.role.PigBoNeck;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 波奇【辘轳首·伸长】：捅中伸出去的头 = 捅中本人。
 *
 * <p>宿主 {@code KnifeStabPayload} 用 {@code target.distanceTo(player) > 3.0} 核对距离，量的是身体；
 * 这里换成"身体与头两者中较近的那个"，其余照宿主原样结算。同理见 {@link PigBoNeckGunReachMixin}。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public abstract class PigBoNeckKnifeReachMixin {
    @Redirect(method = "receive(Lio/wifi/starrailexpress/network/original/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;distanceTo(Lnet/minecraft/world/entity/Entity;)F",
                    remap = true),
            require = 1)
    private float mozzarella$neckReach(ServerPlayer target, Entity attacker) {
        float original = target.distanceTo(attacker);
        return (float) PigBoNeck.reachDistance(target, attacker, original);
    }
}
