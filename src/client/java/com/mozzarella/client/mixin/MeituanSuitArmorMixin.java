package com.mozzarella.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.client.MeituanSuitRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 外卖员服装的自定义盔甲贴图（1.21.1 无 EquipmentAsset 机制）——渲染物品/槽位记录。
 *
 * <p>服务端生成外卖服（黄色染色皮革套）时给物品打上
 * {@code CUSTOM_DATA.meituan_suit=true} 标记。1.21.1 的 {@code HumanoidArmorLayer} 在
 * {@code renderArmorPiece} 里按 {@code ArmorMaterial.Layer.texture()} 取纹理；
 * 这里在 {@code renderArmorPiece} 开头把<b>当前渲染的物品与槽位</b>记入
 * {@link MeituanSuitRenderState}，{@link MeituanSuitLayerMixin} 据此把皮革纹理换成
 * {@code mozzarella:textures/models/armor/meituan_layer_1/2.png}。</p>
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class MeituanSuitArmorMixin {

    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
            at = @At("HEAD"))
    private static void mozzarella$recordSuit(PoseStack poseStack, MultiBufferSource buffer, LivingEntity entity,
            EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        MeituanSuitRenderState.record(entity.getItemBySlot(slot), slot);
    }
}
