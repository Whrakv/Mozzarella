package com.mozzarella.mixin;

import com.mozzarella.item.ModItems;
import com.mozzarella.role.PigBoAttack;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 大地之鞭沿用宿主刀的蓄力包，但服务端命中改为转化或处决。 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public class PigBoKnifeMixin {
    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/KnifeStabPayload;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$pigBoWhip(KnifeStabPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci) {
        ServerPlayer attacker = context.player();
        if (!attacker.getMainHandItem().is(ModItems.EARTH_WHIP)) return;
        ci.cancel();
        if (attacker.serverLevel().getEntity(payload.target()) instanceof ServerPlayer target) {
            PigBoAttack.rightClick(attacker, target);
        }
    }
}
