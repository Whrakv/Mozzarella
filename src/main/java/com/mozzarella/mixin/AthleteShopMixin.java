package com.mozzarella.mixin;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.item.ModItems;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 运动员商店注入雪碧 + 巧乐兹（各 50 金币）。
 * 注入点必须是 {@code getShopEntries(SRERole, Player)}：其余三个重载都只是委托到它。
 */
@Mixin(value = ShopContent.class, remap = false)
public class AthleteShopMixin {

    @Inject(method = "getShopEntries(Lio/wifi/starrailexpress/api/SRERole;Lnet/minecraft/world/entity/player/Player;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$ensureAthleteItems(SRERole role, Player player,
            CallbackInfoReturnable<List<ShopEntry>> cir) {
        if (role == null || !ModRoles.ATHLETE_ID.equals(role.identifier())) {
            return;
        }
        List<ShopEntry> entries = new ArrayList<>(cir.getReturnValue());
        entries.removeIf(e -> e.stack().is(ModItems.SPRITE) || e.stack().is(ModItems.QIAOLEZI));
        entries.add(new ShopEntry(new ItemStack(ModItems.SPRITE), 50, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(new ItemStack(ModItems.QIAOLEZI), 50, ShopEntry.Type.TOOL));
        cir.setReturnValue(entries);
    }
}
