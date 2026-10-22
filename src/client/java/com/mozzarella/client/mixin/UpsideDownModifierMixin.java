package com.mozzarella.client.mixin;

import com.mozzarella.modifier.ModModifiers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让持有【倒立】修饰符的玩家复用原版 Dinnerbone/Grumm 彩蛋的渲染分支（模型上下颠倒 + 动画方向翻转），
 * 而不是自己重新实现 setupRotations 里的位移/旋转数学。第一人称视角不受影响：原版根本不会在第一人称渲染
 * 本人的身体模型，手臂渲染也不会经过这个方法。整合自 Whrakv's Extra Roles，效果不变。
 */
@Mixin(LivingEntityRenderer.class)
public class UpsideDownModifierMixin {

    @Inject(method = "isEntityUpsideDown", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$upsideDownModifier(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Player player
                && WorldModifierComponent.KEY.get(player.level()).isModifier(player, ModModifiers.UPSIDE_DOWN)) {
            cir.setReturnValue(true);
        }
    }
}
