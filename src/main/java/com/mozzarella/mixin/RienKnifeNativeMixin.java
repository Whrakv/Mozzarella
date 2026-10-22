package com.mozzarella.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public abstract class RienKnifeNativeMixin {
    @Redirect(method = "receive", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/api/SRERole;onUseKnifeHit(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/player/Player;)Z"), require = 1)
    private boolean mozzarella$rienKnifeContact(io.wifi.starrailexpress.api.SRERole role,
            net.minecraft.world.entity.player.Player attacker, net.minecraft.world.entity.player.Player victim) {
        RienLogic.recordNativeAttempt(victim, attacker);
        return role.onUseKnifeHit(attacker, victim);
    }
    @WrapMethod(method = "receive(Lio/wifi/starrailexpress/network/original/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V")
    private void mozzarella$rienKnife(KnifeStabPayload payload, ServerPlayNetworking.Context context, Operation<Void> original) {
        RienLogic.nativePacket(context.player(), RienRules.KNIFE, () -> original.call(payload, context));
    }
    @Redirect(method = "receive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V", remap = true), require = 2)
    private void mozzarella$rienKnifeCooldown(ItemCooldowns cooldowns, Item item, int ticks) {
        RienLogic.nativeCooldown(cooldowns, item, ticks);
    }
}
