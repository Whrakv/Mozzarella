package com.mozzarella.client.mixin;

import com.mozzarella.item.SniperAmmo;
import com.mozzarella.role.BadSoyokokodaRole;

import io.wifi.starrailexpress.content.item.SniperRifleItem;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让 R 键装得进凑so 那些高级马格南（消音 / 穿墙 / 贯穿 / 爆破，第 271 项）。
 *
 * <p>宿主的 {@code tryReloadFromKeybind} 扫物品栏时<b>只认普通马格南</b>，包里只有高级弹时
 * 它直接就 return 了，连 {@code RELOAD} 包都不发——服务端那边接管得再好也没用。
 * 所以客户端这边照它的形状重写一遍，只把"有没有子弹"的判定换成
 * {@link SniperAmmo#findAmmo}（它认全部弹种，所以以后再加弹种这里不用动）。</p>
 *
 * <p>真正装哪一发由服务端决定（{@code BadSoyokokodaLogic#handleReload}：副手优先），
 * 这里只负责把包发出去。</p>
 */
@Mixin(value = SniperRifleItem.class, remap = false)
public class BadSoyokokodaReloadMixin {

    @Inject(method = "tryReloadFromKeybind", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private static void mozzarella$reloadCustomAmmo(Player user, CallbackInfo ci) {
        ItemStack rifle = user.getMainHandItem();
        // Bug 修复 105：判定补亡命凑so（loose_soyokokoda）——它的 identifier 与凑so 不同，
        // 只查 isBadSoyokokoda 会漏掉，客户端直接 return，RELOAD 包根本发不出去（装填无反应）。
        if (!rifle.is(TMMItems.SNIPER_RIFLE)
                || !(BadSoyokokodaRole.isBadSoyokokoda(user)
                        || com.mozzarella.role.LooseSoyokokodaRole.isLooseSoyokokoda(user))) {
            return;
        }
        ci.cancel();
        if (user.getCooldowns().isOnCooldown(rifle.getItem())) {
            return;
        }
        if (SniperRifleItem.getAmmoCount(rifle) >= SniperRifleItem.MAX_AMMO) {
            return;
        }
        if (SniperAmmo.findAmmo(user) == null) {
            return;
        }
        ClientPlayNetworking.send(new SniperShootPayload(SniperShootPayload.Action.RELOAD, user.getId()));
        user.getCooldowns().addCooldown(TMMItems.SNIPER_RIFLE, 100);
    }
}
