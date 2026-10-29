package com.mozzarella.mixin;

import com.mozzarella.util.InitialRoleAssignment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModRolesInitialEventRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = ModRolesInitialEventRegister.class, remap = false)
public abstract class InitialKillerKnifeMixin {
    @Redirect(method = "lambda$register$2", slice = @Slice(
            from = @At(value = "FIELD", target = "Lio/wifi/starrailexpress/api/TMMRoles;KILLER:Lio/wifi/starrailexpress/api/SRERole;", remap = false),
            to = @At(value = "FIELD", target = "Lio/wifi/starrailexpress/api/TMMRoles;VIGILANTE:Lio/wifi/starrailexpress/api/SRERole;", remap = false)),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;addItem(Lnet/minecraft/world/item/ItemStack;)Z", remap = true),
            require = 1, remap = false)
    private static boolean mozzarella$skipInitialKnife(ServerPlayer player, ItemStack knife) {
        return InitialRoleAssignment.isAssigning(player) || player.addItem(knife);
    }
}
