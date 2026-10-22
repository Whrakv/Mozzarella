package com.mozzarella.mixin;

import com.mozzarella.role.HaiqingTransfer;
import io.wifi.starrailexpress.api.RoleMethodDispatcher;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记录实际任务收入，含配置变更及并行任务倍率，供命运少女结算净收入。 */
@Mixin(value = RoleMethodDispatcher.class, remap = false)
public class HaiqingQuestBalanceMixin {
    @Inject(method = "callOnFinishQuest(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;IZ)V",
            at = @At("HEAD"), remap = false)
    private static void mozzarella$rememberBalance(Player player, String quest, int streak,
            boolean parallel, CallbackInfo ci) {
        HaiqingTransfer.rememberQuestBalance(player);
    }

    @Inject(method = "callOnFinishQuest(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;IZ)V",
            at = @At("RETURN"), remap = false)
    private static void mozzarella$forgetBalance(Player player, String quest, int streak,
            boolean parallel, CallbackInfo ci) {
        HaiqingTransfer.forgetQuestBalance(player);
    }
}
