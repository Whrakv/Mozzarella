package com.mozzarella.client.mixin;

import com.mozzarella.client.RienScythePose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the actual raised body arms visible only during this charging player's render. */
@Pseudo
@Mixin(targets = "dev.tr7zw.firstperson.LogicHandler", remap = false)
public abstract class RienFirstPersonBodyMixin {
    @Inject(method = {"hideArmsAndItems", "dynamicHandsEnabled"}, at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$rienKeepBodyArms(CallbackInfoReturnable<Boolean> cir) {
        if (RienScythePose.active()) cir.setReturnValue(false);
    }
}
