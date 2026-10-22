package com.mozzarella.mixin;

import com.mozzarella.role.PigBoConversion;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 所有经宿主 GameUtils 发起的击杀统一在此拦截，包括外部职业的特殊武器。 */
@Mixin(value = GameUtils.class, remap = false)
public class PigBoGameUtilsKillMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;Z"
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void mozzarella$limitNearbyKills(Player victim, boolean spawnBody, Player killer,
            ResourceLocation reason, boolean forceDeath, CallbackInfo ci) {
        if (killer instanceof ServerPlayer attacker && victim instanceof ServerPlayer target
                && PigBoConversion.shouldBlock(attacker, target)) {
            PigBoConversion.notifyBlockedKill(attacker, target);
            ci.cancel();
        }
    }
}
