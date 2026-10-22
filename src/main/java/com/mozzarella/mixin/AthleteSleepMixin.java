package com.mozzarella.mixin;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 运动员睡眠任务提速：8s → 4s。直接注入 {@link SREPlayerTaskComponent.SleepTask#tick} 让计时器双倍速度倒数
 * （generateTaskInternal 有多个 return 路径，@Inject(RETURN) 不可靠，故直接改 tick）。
 * 整合自 Koishi 附属模组，效果不变。
 */
@Mixin(SREPlayerTaskComponent.SleepTask.class)
public class AthleteSleepMixin {

    @Shadow
    private int timer;

    @Inject(method = "tick", at = @At("HEAD"))
    private void mozzarella$athleteFastSleep(Player player, CallbackInfo ci) {
        if (!player.isSleeping() || timer <= 0) {
            return;
        }
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(player.level());
        if (gw == null || !gw.isRunning()) {
            return;
        }
        if (!gw.isRole(player, ModRoles.ATHLETE)) {
            return;
        }
        // 额外减 1 → 与宿主 tick 的 -1 合计双倍速度 → 8s 变 4s
        timer--;
    }
}
