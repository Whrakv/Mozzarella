package com.mozzarella.mixin;

import java.util.UUID;

import com.mozzarella.role.PigBoConversion;
import io.wifi.starrailexpress.cca.SREPlayerPoisonComponent;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 鹤顶红等延迟毒杀在施毒时判定目标，限制期间仍能选中但无法施毒。 */
@Mixin(value = SREPlayerPoisonComponent.class, remap = false)
public class PigBoPoisonMixin {
    @Inject(method = "setPoisonTicks(ILjava/util/UUID;)V", at = @At("HEAD"), cancellable = true,
            remap = false)
    private void mozzarella$restrictPoison(int ticks, UUID poisoner, CallbackInfo ci) {
        if (ticks <= 0 || !( ((SREPlayerPoisonComponent) (Object) this).getPlayer() instanceof ServerPlayer victim)
                || poisoner == null || victim.getServer() == null) return;
        ServerPlayer attacker = victim.getServer().getPlayerList().getPlayer(poisoner);
        if (attacker != null && PigBoConversion.shouldBlock(attacker, victim)) {
            PigBoConversion.notifyBlockedKill(attacker, victim);
            ci.cancel();
        }
    }
}
