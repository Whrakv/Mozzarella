package com.mozzarella.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import io.wifi.starrailexpress.network.original.GunShootPayload;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "io.wifi.starrailexpress.network.original.GunShootPayload$Receiver", remap = false)
public abstract class RienGunNativeMixin {
    @Redirect(method = "receive", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/api/SRERole;onGunHit(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/player/Player;)Z"), require = 2)
    private boolean mozzarella$rienGunContact(io.wifi.starrailexpress.api.SRERole role, Player attacker, Player victim) {
        RienLogic.recordNativeAttempt(victim, attacker);
        return role.onGunHit(attacker, victim);
    }
    @WrapMethod(method = "receive(Lio/wifi/starrailexpress/network/original/GunShootPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V")
    private void mozzarella$rienGun(GunShootPayload payload, ServerPlayNetworking.Context context, Operation<Void> original) {
        RienLogic.nativePacket(context.player(), RienRules.REVOLVER, () -> original.call(payload, context));
    }
    @Redirect(method = "receive", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/event/AllowShootRevolverDrop;allowDrop(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/player/Player;)Lio/wifi/starrailexpress/util/TrueFalseResult;"), require = 2)
    private TrueFalseResult mozzarella$rienKeepStaff(AllowShootRevolverDrop event, Player shooter, Player target) {
        TrueFalseResult result = event.allowDrop(shooter, target);
        return RienLogic.resolvingRevolver(shooter) ? TrueFalseResult.FALSE : result;
    }
    @Redirect(method = "receive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V", remap = true), require = 1)
    private void mozzarella$rienGunCooldown(ItemCooldowns cooldowns, Item item, int ticks) {
        RienLogic.nativeCooldown(cooldowns, item, ticks);
    }
}
