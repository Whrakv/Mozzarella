package com.mozzarella.client.mixin;

import com.mozzarella.role.LooseSoyokokodaRole;

import io.wifi.starrailexpress.content.item.SniperRifleItem;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug 修复 137：亡命凑so 开枪后不进入<b>客户端</b>的射击冷却。
 *
 * <p>服务端那条路（{@code BadSoyokokodaLogic#handleShoot}）早已对亡命凑so 跳过冷却；
 * 但宿主客户端 {@code SniperRifleItem.shoot()} 每次开火都会给自己挂一个 80 tick（4 秒）的
 * 物品冷却，客户端 {@code tryShootFromKeybind} 又先查 {@code isOnCooldown} 才发包——
 * 于是亡命凑so 每开一枪都要等 4 秒才能开下一枪（66/137 反复复现的另一半）。
 * 这里在开火收尾把冷却摘掉；装填冷却保留（用户裁定）。</p>
 */
@Mixin(value = SniperRifleItem.class, remap = false)
public class LooseSniperNoShotCooldownMixin {

    @Inject(method = "shoot", at = @At("RETURN"), remap = false, require = 1)
    private static void mozzarella$looseNoShotCooldown(Level level, Player player, ItemStack stack,
            CallbackInfo ci) {
        if (LooseSoyokokodaRole.isLooseSoyokokoda(player) && stack.is(TMMItems.SNIPER_RIFLE)) {
            player.getCooldowns().removeCooldown(TMMItems.SNIPER_RIFLE);
        }
    }
}
