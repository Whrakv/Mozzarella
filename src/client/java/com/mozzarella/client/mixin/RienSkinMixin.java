package com.mozzarella.client.mixin;

import com.mozzarella.client.RienClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class RienSkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$rienSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        var texture = RienClient.texture(((AbstractClientPlayer) (Object) this).getUUID());
        if (texture != null) cir.setReturnValue(new PlayerSkin(texture, null, null, null, PlayerSkin.Model.WIDE, true));
    }
}
