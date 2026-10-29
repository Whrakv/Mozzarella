package com.mozzarella.mixin;

import com.mozzarella.util.InitialRoleAssignment;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.modes.funny.SREBaseCustomizationGameMode;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Scope only the mode's initial role distribution, never later role changes. */
@Mixin(value = SREBaseCustomizationGameMode.class, remap = false)
public abstract class InitialAssignmentSREBaseCustomizationGameModeMixin {
    @Redirect(method = "triggerRoleAssignedEvent", at = @At(value = "INVOKE",
            target = "Lorg/agmas/harpymodloader/events/ModdedRoleAssigned;assignModdedRole(Lnet/minecraft/server/level/ServerPlayer;Lio/wifi/starrailexpress/api/SRERole;)V",
            remap = true), require = 1, remap = false)
    private static void mozzarella$initialAssignment0(ModdedRoleAssigned event, ServerPlayer player, SRERole role) {
        InitialRoleAssignment.run(player, () -> event.assignModdedRole(player, role));
    }
    @Redirect(method = "assignModdedRole", at = @At(value = "INVOKE",
            target = "Lorg/agmas/harpymodloader/events/ModdedRoleAssigned;assignModdedRole(Lnet/minecraft/server/level/ServerPlayer;Lio/wifi/starrailexpress/api/SRERole;)V",
            remap = true), require = 1, remap = false)
    private void mozzarella$initialAssignment1(ModdedRoleAssigned event, ServerPlayer player, SRERole role) {
        InitialRoleAssignment.run(player, () -> event.assignModdedRole(player, role));
    }
}
