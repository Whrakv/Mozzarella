package com.mozzarella.mixin;

import com.mozzarella.modifier.TrainWineManager;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【列车的酒】数杯数的地方。宿主所有"能完成口渴任务"的饮用路径——鸡尾酒、药水 / 蜂蜜瓶、可饮用食物、
 * 自定义物品、西瓜葫芦——都会调 {@code SREPlayerMoodComponent#drinkCocktail}，钩这一处就全覆盖了。
 */
@Mixin(value = SREPlayerMoodComponent.class, remap = false)
public abstract class TrainWineDrinkMixin {

    @Shadow
    @Final
    private Player player;

    @Inject(method = "drinkCocktail", at = @At("HEAD"), remap = false, require = 1)
    private void mozzarella$trainWine(CallbackInfo ci) {
        if (this.player != null && !this.player.level().isClientSide()) {
            TrainWineManager.onDrink(this.player);
        }
    }
}
