package com.mozzarella.mixin;

import com.mozzarella.item.RienFuriosoItem;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Furioso's separate shop icon follows the host's local and global psycho cooldown. */
@Mixin(ItemCooldowns.class)
public abstract class RienFuriosoCooldownMixin {
    @Inject(method = "addCooldown", at = @At("TAIL"), require = 1)
    private void mozzarella$rienCooldownIcon(Item item, int ticks, CallbackInfo ci) {
        if (item == TMMItems.PSYCHO_MODE)
            ((ItemCooldowns)(Object)this).addCooldown(RienFuriosoItem.INSTANCE, ticks);
    }
    @Inject(method = "removeCooldown", at = @At("TAIL"), require = 1)
    private void mozzarella$rienClearIcon(Item item, CallbackInfo ci) {
        if (item == TMMItems.PSYCHO_MODE)
            ((ItemCooldowns)(Object)this).removeCooldown(RienFuriosoItem.INSTANCE);
    }
}
