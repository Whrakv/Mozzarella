package com.mozzarella.client.mixin;

import com.mozzarella.client.PigBoNeckClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 波奇【辘轳首·伸长】期间藏起原本的头和帽子层——头已经被画成了那根长条（见 {@link PigBoNeckClient}）。 */
@Mixin(PlayerRenderer.class)
public abstract class PigBoNeckHeadMixin {
    @Inject(method = "setModelProperties", at = @At("TAIL"), require = 1)
    private void mozzarella$hideNeckHead(AbstractClientPlayer player, CallbackInfo ci) {
        if (PigBoNeckClient.isExtended(player.getUUID())) {
            PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
            model.head.visible = false;
            model.hat.visible = false;
        }
    }
}
