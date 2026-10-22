package com.mozzarella.client.mixin;

import com.mozzarella.client.MeituanSuitRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 外卖员服装的皮革纹理替换（1.21.1）：{@code ArmorMaterial.Layer.texture(Z)} 返回本层
 * 要画的盔甲纹理，当前渲染的物品是外卖服（{@link MeituanSuitRenderState#isSuit}）时
 * 直接换成 {@code mozzarella:textures/models/armor/meituan_layer_1/2.png}——
 * 裤子（LEGS）用 layer_2，其余用 layer_1。
 */
@Mixin(ArmorMaterial.Layer.class)
public abstract class MeituanSuitLayerMixin {

    // Bug 修复 80：纹理 RL 必须与 armor atlas 的 sprite 名一致（带 .png），否则渲染紫黑
    private static final ResourceLocation LAYER_1 =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/models/armor/meituan_layer_1.png");
    private static final ResourceLocation LAYER_2 =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/models/armor/meituan_layer_2.png");

    @Inject(method = "texture(Z)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("HEAD"), cancellable = true)
    private static void mozzarella$suitTexture(boolean dyeable, CallbackInfoReturnable<ResourceLocation> cir) {
        // 1.13.2.24：用 record 时就算好的布尔，别在这里再读一遍物品组件（每帧每件盔甲都会走到）
        if (!MeituanSuitRenderState.currentIsSuit()) {
            return;
        }
        cir.setReturnValue(MeituanSuitRenderState.currentSlot() == EquipmentSlot.LEGS ? LAYER_2 : LAYER_1);
    }
}
