package com.mozzarella.mixin;

import com.mozzarella.athlete.AthleteTracker;
import com.mozzarella.item.ModItems;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 运动员饮食检测：喝完雪碧 / 吃完巧乐兹时把事件写入 {@link AthleteTracker}，由 AthleteSprintMixin 轮询。
 * 整合自 Koishi 附属模组，效果不变。
 */
@Mixin(LivingEntity.class)
public class AthleteItemMixin {

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void mozzarella$detectAthleteConsume(CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer sp)) {
            return;
        }
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(sp.level());
        if (gw == null || !gw.isRole(sp, ModRoles.ATHLETE)) {
            return;
        }
        ItemStack used = sp.getUseItem();
        if (used.is(ModItems.SPRITE)) {
            AthleteTracker.pendingSprite.add(sp.getUUID());
        } else if (used.is(ModItems.QIAOLEZI)) {
            AthleteTracker.pendingQiaolezi.add(sp.getUUID());
        }
    }
}
