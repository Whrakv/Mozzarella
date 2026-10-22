package com.mozzarella.mixin;

import com.mozzarella.item.ModItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.RoleShopHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 仇杀客商店初始化完成后追加【伪装左轮手枪】（50 金币）。整合自 Koishi 附属模组，效果不变。
 */
@Mixin(value = RoleShopHandler.class, remap = false)
public class ShopInitMixin {

    @Inject(method = "initializeBloodFeudistShop", at = @At("TAIL"), remap = false)
    private static void mozzarella$addBloodFeudistItems(CallbackInfo ci) {
        RoleShopHandler.BLOOD_FEUDIST_SHOP.removeIf(e -> e.stack().is(ModItems.FAKE_REVOLVER));
        RoleShopHandler.BLOOD_FEUDIST_SHOP.add(
                new ShopEntry(new ItemStack(ModItems.FAKE_REVOLVER), 50, ShopEntry.Type.WEAPON));
    }
}
