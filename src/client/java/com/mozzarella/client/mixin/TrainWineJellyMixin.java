package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.TrainWineClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【列车的酒】果冻弹跳：在玩家渲染器缩放模型的那一步（原版在这里乘 0.9375）再乘上弹跳倍率。
 * 此时坐标原点就在脚底、Y 轴朝上，所以是以脚底为支点上下压缩、左右鼓起——和示范视频一样脚不离地。
 */
@Mixin(PlayerRenderer.class)
public abstract class TrainWineJellyMixin {
    @Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
            at = @At("TAIL"), require = 1)
    private void mozzarella$jelly(AbstractClientPlayer player, PoseStack poses, float partialTick, CallbackInfo ci) {
        float[] s = TrainWineClient.jellyScale(player, partialTick);
        if (s != null) {
            poses.scale(s[0], s[1], s[0]);
        }
    }
}
