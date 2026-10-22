package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.client.WormClientControl;
import com.mozzarella.config.MozzarellaConfig;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「区：旁观者透视」的<b>最终兜底</b>（1.13.2.2）。
 *
 * <p>1.13.2.1 用 {@code CommonInstinctEvents} 屏蔽当区时的透视，但宿主的
 * {@code InstinctManager#getInstinctHighlight} 里有几条分支是<b>在事件之前就 return 的</b>：
 * 死亡惩罚类型 1（对玩家返回白色轮廓）、类型 2（不给），以及事件之后那段默认着色。
 * 只要有一条漏网，"维持区状态时仍能看见透视"就依然成立；而且当区的玩家是<b>死者</b>，
 * 根本不会走 {@code ALIVE_*} 那条事件（详见 {@code MozzarellaClient#registerWormSpectatorXray}）。</p>
 *
 * <p>所以这里直接在方法 <b>HEAD 短路</b>：当<b>配置关闭且本地玩家正在当区</b>时，一律返回
 * {@code OptionalInt.empty()}（无高亮）——不管宿主内部原本会走哪条分支，屏幕上都不会再有任何
 * 直觉透视轮廓。停止当区后本 mixin 立即不再干预，旁观者透视照旧。</p>
 *
 * <p>用原生 {@code @Inject}（而非 MixinExtras 的 {@code @ModifyReturnValue}）：mozzarella 没有
 * 声明 mixinextras 依赖，HEAD 短路本身也比改返回值更彻底、更省事。</p>
 *
 * <p>{@code require = 0}：宿主若改了这个方法的名字/签名，本 mixin 只会静默不生效（并留下警告），
 * 不会让客户端崩在启动或进世上。方法描述符用 yarn 名书写，与 mozzarella 其余宿主类 mixin 一致。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public class WormInstinctXrayMixin {

    @Inject(
            method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$hideXrayWhileWorm(Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        if (MozzarellaConfig.get().wormSpectatorXray) {
            return; // 配置开：保留旁观者透视
        }
        if (!WormClientControl.isControlling()) {
            return; // 不当区：一切照旧
        }
        cir.setReturnValue(OptionalInt.empty()); // 当区且配置关：不留任何透视轮廓
    }
}
