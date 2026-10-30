package com.mozzarella.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mozzarella.role.PigBoAttack;
import com.mozzarella.role.PigBoConversion;
import io.wifi.starrailexpress.api.GameMode;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 宿主基础击杀奖励之外，还有受害者职业额外奖励；两处都要拦。
 *
 * <p>2.3.0 起用 {@code @WrapOperation} 而不是 {@code @Redirect}：宿主新加的
 * {@code PumpkinDeathMixin}（南瓜精）也包了同一条 {@code grantKillCoin} 调用，
 * 多个 WrapOperation 会层层嵌套、互不冲突，Redirect 则可能和它抢同一条指令。</p>
 */
@Mixin(value = GameMode.class, remap = false)
public class PigBoCoinMixin {
    @WrapOperation(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;Z"
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;Z)V",
            at = @At(value = "INVOKE", target = "Lio/wifi/starrailexpress/api/SRERole;"
                    + "grantKillCoin(Lnet/minecraft/world/entity/player/Player;)V"), remap = false)
    private void mozzarella$skipExtraReward(SRERole victimRole, Player killer, Operation<Void> original,
            Player victim, boolean spawnBody, Player originalKiller, ResourceLocation reason, boolean forceDeath) {
        if (!PigBoConversion.isConverted(victim) && !PigBoAttack.WHIP_DEATH.equals(reason)) {
            original.call(victimRole, killer);
        }
    }
}
