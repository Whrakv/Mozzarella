package com.mozzarella.mixin;

import com.mozzarella.role.rien.RienLogic;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameUtils.class, remap = false, priority = 2100)
public abstract class RienGameUtilsMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At("HEAD"), require = 1)
    private static void mozzarella$rienAttempt(Player victim, boolean body, Player killer, ResourceLocation reason,
            boolean force, CallbackInfo ci) { RienLogic.recordNativeAttempt(victim, killer); }

    /** SRE 4.5 queues the actual death; bind the current attack to that exact queued request. */
    @Redirect(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;execute(Ljava/lang/Runnable;)V", remap = true),
            require = 1)
    private static void mozzarella$rienBindDeathRequest(MinecraftServer server, Runnable task,
            Player victim, boolean body, Player killer, ResourceLocation reason, boolean force) {
        server.execute(RienLogic.bindKillRequest(victim, killer,
                com.mozzarella.util.KillSettlement.bind(victim, killer, task)));
    }
}
