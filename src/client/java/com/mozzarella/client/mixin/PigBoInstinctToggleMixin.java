package com.mozzarella.client.mixin;

import com.mozzarella.role.PigBoRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 大地之鞭属于 KnifeItem，宿主会在手持刀具时无视直觉关闭状态。 */
@Mixin(value = SREClient.class, remap = false)
public class PigBoInstinctToggleMixin {
    @Inject(method = "isInstinctEnabled", at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$honorPigBoInstinctToggle(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || SREClient.isInstinctToggleEnabled
                || SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) return;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        SRERole role = SREClient.gameComponent.getRole(player);
        if (role != null && PigBoRole.ID.equals(role.identifier())) {
            cir.setReturnValue(false);
        }
    }
}
