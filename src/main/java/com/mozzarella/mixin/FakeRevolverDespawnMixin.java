package com.mozzarella.mixin;

import com.mozzarella.item.ModItems;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 伪装左轮掉落物永久不消失，且保持自然旋转动画。整合自 Koishi 附属模组，效果不变。
 */
@Mixin(ItemEntity.class)
public class FakeRevolverDespawnMixin {

    @Shadow
    private int age;

    @Inject(method = "tick", at = @At("HEAD"))
    private void mozzarella$preventFakeRevolverDespawn(CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!self.getItem().is(ModItems.FAKE_REVOLVER)) return;
        // 保持 age 在 5900 以下，永不触发消失（6000 tick 消失）；动画照常播放
        if (age >= 5900) age = 5900;
    }
}
