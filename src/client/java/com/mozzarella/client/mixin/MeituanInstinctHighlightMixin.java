package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.MeituanRole;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 外卖员在<b>杀手直觉</b>里显示自身职业色高亮（1.13.2.12 需求 2，默认关）。
 *
 * <p>配 {@code meituanInstinctHighlight} 打开后，凡是能看到直觉的人（杀手阵营的直觉视野）
 * 看外卖员时，轮廓就是外卖职业色 {@code #E1E347}——相当于外卖员对外暴露自己的位置。
 * 关掉时本 mixin 完全不介入，宿主原本给外卖员算出来的结果（通常是"无高亮"）照旧。</p>
 *
 * <p>只在目标<b>存活且非旁观</b>时接管：死亡惩罚轮廓（宿主对死者的白色/无色分支）与旁观者透视
 * 仍按宿主自己的规则走，免得把"看到尸体"也染成职业色。</p>
 *
 * <p>写法与 {@link WormInstinctXrayMixin} 同一范式：宿主类是 {@code remap = false} 的
 * {@code targets} 写法，方法描述符按 yarn 名书写，{@code require = 0} 兜底——宿主若改了方法签名，
 * 这里只静默失效并留一条警告，不会崩客户端。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public class MeituanInstinctHighlightMixin {

    @Inject(
            method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$meituanHighlight(Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        if (!MozzarellaConfig.get().meituanInstinctHighlight) {
            return; // 配置关：一切照旧
        }
        if (!(target instanceof Player player) || !MeituanRole.isMeituan(player)) {
            return; // 不是外卖员：不是我们管的目标
        }
        if (!player.isAlive() || player.isSpectator()) {
            return; // 死者 / 旁观：仍走宿主自己的轮廓规则
        }
        cir.setReturnValue(OptionalInt.of(MeituanRole.COLOR));
    }
}
