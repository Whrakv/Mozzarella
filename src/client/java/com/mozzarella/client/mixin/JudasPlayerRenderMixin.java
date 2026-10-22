package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 遁影中的堕化犹大：整个玩家渲染直接取消，只剩地上那道影子。
 *
 * <p><b>为什么不用 {@code isInvisibleTo}</b>：那个方法不是"渲不渲染"的开关，它只在实体<b>已经</b>
 * 隐身时用来决定队友能否看见；决定渲染的是 {@code isInvisible()}。而且就算真设了隐身也不够——
 * 原版隐身只隐藏身体，装备层与手持物仍会照常渲染，会看到一把刀浮在空中。</p>
 *
 * <p>所以照宿主亡语杀手 {@code InsaneKillerRenderMixin} 的做法，在 {@code PlayerRenderer#render}
 * 的 HEAD 直接 cancel：身体、装备、手持物、名字牌一并消失，这才是设计要的"玩家模型消失"。</p>
 *
 * <p>对他本人同样生效——他此刻就是地上那道影子，第三人称看自己也不该看到人形；
 * 第一人称的手部渲染走的是另一条路径（{@code ItemInHandRenderer}），不受影响。</p>
 */
@Mixin(PlayerRenderer.class)
public class JudasPlayerRenderMixin {

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$hideShadowedJudas(AbstractClientPlayer player, float yaw, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (JudasShadowClientState.isInShadow(player.getUUID())) {
            ci.cancel();
        }
    }
}
