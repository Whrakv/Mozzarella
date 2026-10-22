package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.client.PigBoClientState;
import com.mozzarella.role.PigBoRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 仅把牛福波奇大帝已能透视到的被转化玩家轮廓改为棕色。 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public class PigBoInstinctColorMixin {
    private static final int CONVERTED_BROWN = 0x8B5A2B;

    @Inject(
            method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void mozzarella$convertedOutline(Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        OptionalInt original = cir.getReturnValue();
        if (original == null || original.isEmpty() || !(target instanceof Player other)
                || !PigBoClientState.isConverted(other.getUUID())
                || !GameUtils.isPlayerAliveAndSurvival(other)) {
            return;
        }

        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || self == other || !GameUtils.isPlayerAliveAndSurvival(self)
                || !SREClient.isInstinctEnabled() || SREClient.gameComponent == null
                || !SREClient.gameComponent.isRunning()) {
            return;
        }
        SRERole role = SREClient.gameComponent.getRole(self);
        if (role != null && PigBoRole.ID.equals(role.identifier())) {
            cir.setReturnValue(OptionalInt.of(CONVERTED_BROWN));
        }
    }
}
