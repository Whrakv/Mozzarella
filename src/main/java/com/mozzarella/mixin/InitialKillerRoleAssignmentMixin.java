package com.mozzarella.mixin;

import com.mozzarella.util.InitialRoleAssignment;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.modes.SREMurderGameMode;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SREMurderGameMode.class, remap = false)
public abstract class InitialKillerRoleAssignmentMixin {
    @Redirect(method = "assignRole", at = @At(value = "INVOKE",
            target = "Lorg/agmas/harpymodloader/events/ModdedRoleAssigned;assignModdedRole(Lnet/minecraft/server/level/ServerPlayer;Lio/wifi/starrailexpress/api/SRERole;)V",
            remap = true), require = 1, remap = false)
    private static void mozzarella$markInitialAssignment(ModdedRoleAssigned event, ServerPlayer player, SRERole role) {
        InitialRoleAssignment.run(player, () -> event.assignModdedRole(player, role));
    }
}
