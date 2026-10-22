package com.mozzarella.mixin;

import java.util.Set;
import com.mozzarella.role.rien.RienLogic;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The native outer fan can hit without killing; those hits also transform a staff. */
@Mixin(targets = "org.agmas.noellesroles.content.item.ShortShotgunItem", remap = false)
public abstract class RienShotgunMixin {
    @Redirect(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V", remap = true), remap = true, require = 1)
    private void mozzarella$rienReserveStaff(net.minecraft.world.item.ItemStack stack, int amount,
            net.minecraft.world.entity.LivingEntity user, net.minecraft.world.entity.EquipmentSlot slot) {
        if (stack.getItem() instanceof com.mozzarella.item.RienWeaponItem) return;
        stack.hurtAndBreak(amount, user, slot);
    }
    @Redirect(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V", remap = true), remap = true, require = 1)
    private void mozzarella$rienShotgunCooldown(net.minecraft.world.item.ItemCooldowns cooldowns,
            net.minecraft.world.item.Item item, int ticks) {
        RienLogic.nativeCooldown(cooldowns, item, ticks);
    }
    // 4.4.5：宿主把 applyFanEffect 从「方向 + 半角」改成了「起点 + 瞄点 + 半角的余弦」
    // （private static void applyFanEffect(Level, Player, Vec3 origin, Vec3 aim, double cosHalfAngle,
    //   double minRange, double maxRange, boolean lethal, Set<Integer>)），
    // 多了一个 Vec3 参数。回调签名必须与目标逐字相等——差一个类型不是"注入被跳过"，
    // 而是 Mixin APPLY 直接抛异常、开局即崩，所以要跟着改。
    @Inject(method = "applyFanEffect", at = @At("TAIL"), require = 1)
    private static void mozzarella$rienFan(Level level, Player shooter, Vec3 origin, Vec3 aim,
            double cosHalfAngle, double minRange, double maxRange, boolean lethal,
            Set<Integer> hitIds, CallbackInfo ci) {
        for (int id : hitIds)
            if (level.getEntity(id) instanceof Player target) RienLogic.recordNativeAttempt(target, shooter);
    }
}
