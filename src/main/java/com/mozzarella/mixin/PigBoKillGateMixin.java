package com.mozzarella.mixin;

import com.mozzarella.role.PigBoConversion;
import io.wifi.starrailexpress.api.GameMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在宿主统一死亡入口拦截，连 forceKillPlayer 也不能绕过附近的转化限制。 */
@Mixin(value = GameMode.class, remap = false)
public class PigBoKillGateMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;Z"
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$limitNearbyKills(Player victim, boolean spawnBody, Player killer,
            ResourceLocation reason, boolean forceDeath, CallbackInfo ci) {
        if (killer instanceof ServerPlayer attacker && victim instanceof ServerPlayer target
                && PigBoConversion.shouldBlock(attacker, target)) {
            PigBoConversion.notifyBlockedKill(attacker, target);
            ci.cancel();
        }
    }
}
