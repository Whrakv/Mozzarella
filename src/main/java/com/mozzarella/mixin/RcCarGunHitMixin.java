package com.mozzarella.mixin;

import com.mozzarella.entity.RcCarEntity;

import io.wifi.starrailexpress.network.original.GunShootPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第 169 项（用户 9/30）：枪打中【摄影车】时把车拆了。
 *
 * <p>客户端那边已经靠 {@code RcCarTargeting} 让每一把枪都能把小车算成命中目标，
 * 但宿主这个接收端的分支链只认 {@code ServerPlayer}——不认的话它会一路落到末尾的
 * "播枪声 + 枪口火焰"，也就是"枪响了、车还在"。这里在 HEAD 补一刀把车拆掉，
 * <b>不 cancel</b>：让宿主照常把这一枪走完（该响的响、该扣的扣），
 * 只是它拿到的目标不是人，谁也不会死。</p>
 *
 * <p>与 {@code FakerDummyGunHitMixin} 同一个注入点、同一种做法：那边管【假玩家】，
 * 这里管【摄影车】。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.GunShootPayload$Receiver", remap = false)
public class RcCarGunHitMixin {

    @Inject(method = "receive", at = @At("HEAD"), remap = false)
    private void mozzarella$shootRcCar(GunShootPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        Entity reported = player.serverLevel().getEntity(payload.target());
        // 车上的人除外（第 169 项：骑在车上左键不该自毁）
        if (reported instanceof RcCarEntity car && !car.isRemoved() && !car.isRiddenBy(player)) {
            car.destroyCar();
        }
    }
}
