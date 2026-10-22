package com.mozzarella.mixin;

import java.util.UUID;

import com.mozzarella.item.EarthWhipItem;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.replay.GameReplayManager;
import io.wifi.starrailexpress.content.item.KnifeItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 大地之鞭命中由服务端记录带目标的事件，跳过宿主无目标的物品使用事件。 */
@Mixin(KnifeItem.class)
public class PigBoWhipReplayMixin {
    @Redirect(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;"
            + "Lnet/minecraft/world/entity/LivingEntity;I)V",
            at = @At(value = "INVOKE", target = "Lio/wifi/starrailexpress/api/SRERole;"
                    + "onUseKnife(Lnet/minecraft/world/entity/player/Player;)Z", remap = false))
    private boolean mozzarella$allowWhipForAnyRole(SRERole role, Player player) {
        return (Object) this instanceof EarthWhipItem || role.onUseKnife(player);
    }

    @Redirect(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;"
            + "Lnet/minecraft/world/entity/LivingEntity;I)V",
            at = @At(value = "INVOKE", target = "Lio/wifi/starrailexpress/api/replay/GameReplayManager;"
                    + "recordItemUse(Ljava/util/UUID;Lnet/minecraft/resources/ResourceLocation;)V", remap = false))
    private void mozzarella$recordTargetInstead(GameReplayManager manager, UUID player, ResourceLocation item) {
        if (!((Object) this instanceof EarthWhipItem)) {
            manager.recordItemUse(player, item);
        }
    }
}
