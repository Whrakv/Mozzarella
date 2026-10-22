package com.mozzarella.mixin;

import com.mozzarella.role.rien.RienLogic;
import io.wifi.starrailexpress.api.GameMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Central fallback also covers foreign/special weapons while the spoon directive is locked. */
@Mixin(value = GameMode.class, remap = false)
public abstract class RienKillGateMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$rienLocked(Player victim, boolean body, Player killer, ResourceLocation reason, boolean force, CallbackInfo ci) {
        if (RienLogic.blocksKill(killer, victim, reason)) ci.cancel();
    }
}
