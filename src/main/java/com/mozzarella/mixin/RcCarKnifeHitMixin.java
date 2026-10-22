package com.mozzarella.mixin;

import com.mozzarella.entity.RcCarEntity;

import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第 169 项：刀捅到【摄影车】上时把车拆掉。
 *
 * <p>刀的攻击是自家那条 {@code KnifeStabPayload}（不在原版伤害那条路上），
 * 所以车自己的 {@code hurt} 收不到——这里补一刀。宿主拿到"目标是车"会干净地退出去，
 * 于是击杀/耐久/冷却都不会发生，缺的只有捅刀的音效与挥手动作，跟【假玩家】那边一样自己补。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public class RcCarKnifeHitMixin {

    @Inject(method = "receive", at = @At("HEAD"), remap = false)
    private void mozzarella$stabRcCar(KnifeStabPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        Entity target = player.serverLevel().getEntity(payload.target());
        // 车上的人除外（第 169 项：骑在车上左键不该自毁）
        if (!(target instanceof RcCarEntity car) || car.isRemoved() || car.isRiddenBy(player)
                || car.distanceTo(player) > 4.0) {
            return;
        }
        car.level().playSound(null, car.blockPosition(), TMMSounds.ITEM_KNIFE_STAB,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.swing(InteractionHand.MAIN_HAND);
        car.destroyCar();
    }
}
