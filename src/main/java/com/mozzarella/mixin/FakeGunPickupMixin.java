package com.mozzarella.mixin;

import com.mozzarella.item.ModItems;
import com.mozzarella.role.FakerRole;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 【伪造枪】丢在地上后<b>只有伪造家捡得起</b>（投稿原文）。
 * 别人踩上去什么也不会发生，连提示都没有——那把枪对他们来说就是块看得见摸不着的道具。
 */
@Mixin(ItemEntity.class)
public class FakeGunPickupMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void mozzarella$onlyFakerPicksUpFakeGun(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!self.getItem().is(ModItems.FAKE_GUN)) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !FakerRole.isFaker(serverPlayer)) {
            ci.cancel();
        }
    }
}
