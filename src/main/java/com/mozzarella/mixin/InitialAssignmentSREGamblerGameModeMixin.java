package com.mozzarella.mixin;

import com.mozzarella.util.InitialRoleAssignment;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.modes.funny.SREGamblerGameMode;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Scope only the mode's initial role distribution, never later role changes. */
@Mixin(value = SREGamblerGameMode.class, remap = false)
public abstract class InitialAssignmentSREGamblerGameModeMixin {
    @Redirect(method = "initializeGame", at = @At(value = "INVOKE",
            target = "Lorg/agmas/harpymodloader/events/ModdedRoleAssigned;assignModdedRole(Lnet/minecraft/server/level/ServerPlayer;Lio/wifi/starrailexpress/api/SRERole;)V",
            remap = true), require = 2, remap = false)
    private void mozzarella$initialAssignment0(ModdedRoleAssigned event, ServerPlayer player, SRERole role) {
        InitialRoleAssignment.run(player, () -> event.assignModdedRole(player, role));
    }
}
