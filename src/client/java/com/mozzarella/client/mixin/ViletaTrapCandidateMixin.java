package com.mozzarella.client.mixin;

import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把设陷师的三种陷阱实体放进"直觉轮廓候选白名单"。
 *
 * <p>宿主的 {@code SREClient#isInstinctHighlightCandidate} 是一张写死的七类白名单
 * （音符盒 / 玩家 / 尸体 / 物品 / 傀儡 / 鞭炮 / 方块展示），<b>三个陷阱都不在里面</b>——
 * 不补这一条，就算 {@code RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT} 里给维蕾塔算出了深紫，
 * 也永远不会写进直觉缓存、永远不会画轮廓（项目里雾雨魔理沙那条追踪已经踩过同样的坑）。</p>
 *
 * <p>放行只影响"能不能成为候选"，具体谁看到什么颜色仍由直觉监听器按观察者职业决定，
 * 所以这里对非维蕾塔玩家不会多出任何轮廓。</p>
 */
@Mixin(value = SREClient.class, remap = false)
public class ViletaTrapCandidateMixin {

    @Inject(method = "isInstinctHighlightCandidate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$viletaTrapIsCandidate(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (target == null) {
            return;
        }
        String name = target.getClass().getName();
        if (name.equals("org.agmas.noellesroles.content.entity.MudTrapEntity")
                || name.equals("org.agmas.noellesroles.content.entity.TripwireTrapEntity")
                || name.equals("org.agmas.noellesroles.content.entity.TrapperNetEntity")) {
            cir.setReturnValue(true);
        }
    }
}
