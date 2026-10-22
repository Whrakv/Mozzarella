package com.mozzarella.mixin;

import com.mozzarella.entity.RienGrenadeEntity;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import io.wifi.starrailexpress.content.entity.GrenadeEntity;
import io.wifi.starrailexpress.content.item.GrenadeItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GrenadeItem.class)
public abstract class RienGrenadeNativeMixin {
    @Redirect(method = "releaseUsing", at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)Lio/wifi/starrailexpress/content/entity/GrenadeEntity;"), require = 1)
    private GrenadeEntity mozzarella$rienProjectile(EntityType<?> type, Level level) {
        var batch = RienLogic.resolvingAttack();
        if (batch != null && batch.weapon == RienRules.GRENADE && level instanceof ServerLevel server
                && server.getPlayerByUUID(batch.owner) instanceof ServerPlayer owner)
            return new RienGrenadeEntity(server, owner, batch);
        return new GrenadeEntity(type, level);
    }
    @Redirect(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"), require = 1)
    private void mozzarella$rienReserveUntilImpact(ItemStack stack, int count, LivingEntity user) {
        if (stack.getItem() instanceof RienWeaponItem item && item.form == RienRules.GRENADE) return;
        stack.consume(count, user);
    }
}
