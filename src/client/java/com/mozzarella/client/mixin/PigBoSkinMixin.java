package com.mozzarella.client.mixin;

import com.mozzarella.client.PigBoClientState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 所有人眼中的被转化者使用 Noor 默认皮肤，或科比主题彩蛋皮肤。 */
@Mixin(value = AbstractClientPlayer.class, priority = 2000)
public abstract class PigBoSkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void mozzarella$convertedSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        ResourceLocation texture = PigBoClientState.convertedTexture(player.getUUID());
        if (texture != null) {
            cir.setReturnValue(new PlayerSkin(texture, null, null, null, PlayerSkin.Model.WIDE, true));
        }
    }
}
