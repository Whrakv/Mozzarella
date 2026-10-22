package com.mozzarella.mixin;

import com.mozzarella.role.NatsumeMindControl;
import com.mozzarella.role.PigBoConversion;

import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 夏目安安【洗脑·使用物品】导致误杀时，把小脑惩罚从被操控者转移给夏目。
 *
 * <p>宿主 {@code XiaoNaoHandler} 只在一处调用 {@code canXiaonao}，返回 true 即该 killer 本次免罚。
 * 归因与免罚的完整理由见 {@link NatsumeMindControl}。</p>
 */
@Mixin(value = SRERole.class, remap = false)
public class XiaonaoBlameShiftMixin {

    @Inject(method = "canXiaonao(Lnet/minecraft/world/entity/player/Player;"
            + "Lnet/minecraft/world/entity/player/Player;"
            + "Lnet/minecraft/resources/ResourceLocation;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$shiftBlameToNatsume(Player victim, Player killer, ResourceLocation deathReason,
            CallbackInfoReturnable<Boolean> cir) {
        if (PigBoConversion.isConverted(victim) && !PigBoConversion.keepsXiaonao(victim.getUUID())) {
            cir.setReturnValue(true);
            return;
        }
        if (NatsumeMindControl.tryShiftBlame(killer, deathReason)) {
            cir.setReturnValue(true);
        }
    }
}
