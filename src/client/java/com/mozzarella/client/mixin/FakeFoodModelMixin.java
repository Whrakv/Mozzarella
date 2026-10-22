package com.mozzarella.client.mixin;

import com.mozzarella.item.FakeFoodItem;

import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 已经塞进别人背包的【伪造食物】要长得和被顶替的那份一模一样。
 *
 * <p>钩在 {@code ItemRenderer#getModel} 上一处就够——背包格子、手上、掉在地上，
 * 所有画物品的地方最后都从这里取模型。名字那边由 {@code FakeFoodItem#getName} 负责，
 * 两处合起来就完全看不出破绽。</p>
 */
@Mixin(ItemRenderer.class)
public abstract class FakeFoodModelMixin {

    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void mozzarella$disguiseFakeFood(ItemStack stack, Level level, LivingEntity entity, int seed,
            CallbackInfoReturnable<BakedModel> cir) {
        if (!(stack.getItem() instanceof FakeFoodItem)) {
            return;
        }
        ItemStack appearance = FakeFoodItem.disguiseAppearance(stack);
        if (appearance == null) {
            return;
        }
        BakedModel model = ((ItemRenderer) (Object) this).getItemModelShaper().getItemModel(appearance);
        if (model != null) {
            cir.setReturnValue(model);
        }
    }
}
