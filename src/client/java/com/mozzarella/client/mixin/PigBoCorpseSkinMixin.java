package com.mozzarella.client.mixin;

import com.mozzarella.client.PigBoClientState;
import io.wifi.starrailexpress.client.render.entity.PlayerBodyEntityRenderer;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 尸体不调用玩家 getSkin，须按尸体主人 UUID 单独保持转化时的皮肤。 */
@Mixin(PlayerBodyEntityRenderer.class)
public class PigBoCorpseSkinMixin {
    @Inject(method = "getTextureLocation(Lio/wifi/starrailexpress/content/entity/PlayerBodyEntity;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$convertedCorpseSkin(PlayerBodyEntity body, CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation texture = PigBoClientState.convertedTexture(body.getPlayerUuid());
        if (texture != null) cir.setReturnValue(texture);
    }
}
