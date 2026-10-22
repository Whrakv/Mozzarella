package com.mozzarella.client.mixin;

import com.mozzarella.client.RienClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The downloaded skin's mask is its hat layer. Remove that layer after the first Furioso. */
@Mixin(PlayerRenderer.class)
public abstract class RienHatMixin {
    @Inject(method = "setModelProperties", at = @At("TAIL"), require = 1)
    private void mozzarella$rienMask(AbstractClientPlayer player, CallbackInfo ci) {
        int phase = RienClient.skinPhase(player.getUUID());
        if (phase > 0) ((PlayerRenderer) (Object) this).getModel().hat.visible = phase == 1;
    }
}
