package com.mozzarella.client.mixin;

import java.util.Collection;
import com.mozzarella.client.RienScythePose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional EMF 3.2 compatibility, including ASM maths which ignores per-part pauses. */
@Pseudo
@Mixin(targets = "traben.entity_model_features.models.parts.EMFModelPartRoot", remap = false)
public abstract class RienEmfPoseMixin {
    @Shadow public abstract Collection<?> getAllVanillaPartsEMF();

    @Inject(method = {"animate", "triggerManualAnimation"}, at = @At("RETURN"), require = 1)
    private void mozzarella$rienAfterEmf(CallbackInfo ci) {
        if (RienScythePose.active()) RienScythePose.afterEmf(getAllVanillaPartsEMF());
    }
}
