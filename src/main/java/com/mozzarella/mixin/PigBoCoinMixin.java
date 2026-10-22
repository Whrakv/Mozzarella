package com.mozzarella.mixin;

import com.mozzarella.role.PigBoAttack;
import com.mozzarella.role.PigBoConversion;
import io.wifi.starrailexpress.api.GameMode;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 宿主基础击杀奖励之外，还有受害者职业额外奖励；两处都要拦。 */
@Mixin(value = GameMode.class, remap = false)
public class PigBoCoinMixin {
    @Redirect(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;Z"
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At(value = "INVOKE", target = "Lio/wifi/starrailexpress/api/SRERole;"
                    + "grantKillCoin(Lnet/minecraft/world/entity/player/Player;)V"), remap = false)
    private void mozzarella$skipExtraReward(SRERole victimRole, Player killer,
            Player victim, boolean spawnBody, Player originalKiller, ResourceLocation reason, boolean forceDeath) {
        if (!PigBoConversion.isConverted(victim) && !PigBoAttack.WHIP_DEATH.equals(reason)) {
            victimRole.grantKillCoin(killer);
        }
    }
}
