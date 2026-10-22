package com.mozzarella.mixin;

import com.mozzarella.item.ModItems;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 伪装左轮丢弃后任何玩家都无法拾取。整合自 Koishi 附属模组，效果不变。
 */
@Mixin(ItemEntity.class)
public class FakeRevolverPickupMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void mozzarella$preventFakeRevolverPickup(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.getItem().is(ModItems.FAKE_REVOLVER)) {
            ci.cancel();
        }
    }
}
