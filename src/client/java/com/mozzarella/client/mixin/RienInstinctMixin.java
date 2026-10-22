package com.mozzarella.client.mixin;

import java.util.OptionalInt;
import com.mozzarella.client.RienClient;
import com.mozzarella.role.RienRole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public abstract class RienInstinctMixin {
    @Inject(method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("RETURN"), cancellable = true, require = 1)
    private static void mozzarella$rienOrderTarget(Entity entity, CallbackInfoReturnable<OptionalInt> cir) {
        if (entity instanceof Player p && RienRole.isRien(Minecraft.getInstance().player) && SREClient.isInstinctEnabled()
                && RienClient.target(p.getUUID()) && cir.getReturnValue().isPresent())
            cir.setReturnValue(OptionalInt.of(0xA9DFFF));
    }
}
