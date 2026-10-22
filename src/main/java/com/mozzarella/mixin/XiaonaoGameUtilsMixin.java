package com.mozzarella.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mozzarella.scoreboard.XiaonaoPenalty;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 第 237 项（用户 2026/10/1）：小脑惩罚 +1 的<b>兜底钩子</b>。
 *
 * <p>主钩子见 {@link XiaonaoHandlerMixin}——它挂在宿主那个合成 lambda 上，宿主一旦重命名
 * （很常见）就会静默失效（{@code defaultRequire = 0}）。这里退一步，从"效果"侧兜住：
 * 小脑惩罚的处死调用是 {@code GameUtils.killPlayer(<凶手>, true, null, shot_innocent)}
 * ——<b>击杀者为 null</b> 且死因是 {@code shot_innocent}。</p>
 *
 * <p>为什么这个判据够用（已用 grep 核对宿主 4.4.4 全部用法）：仓库里另外两处
 * {@code shot_innocent} 处死（{@code NRDeathEvents}、{@code TraitorAndModifiers}）都把
 * "原受害者"当成击杀者传进去（非 null），只有小脑惩罚这一处传 {@code null}；
 * 而宿主自己注释也写明 {@code shot_innocent} 就是"误杀后的惩罚性死亡"。
 * 加上 {@link XiaonaoPenalty#award} 内部按 tick 去重，两条钩子同时命中也不会重复计数。</p>
 */
@Mixin(value = io.wifi.starrailexpress.game.GameUtils.class)
public class XiaonaoGameUtilsMixin {

    /** 死因 path：{@code Noellesroles.id("shot_innocent")} 与宿主 {@code DeathReasons.SHOT_INNOCENT} 一致。 */
    private static final String SHOT_INNOCENT = "shot_innocent";

    @Inject(
            method = "killPlayer(Lnet/minecraft/world/entity/player/Player;Z"
                    + "Lnet/minecraft/world/entity/player/Player;"
                    + "Lnet/minecraft/resources/ResourceLocation;)V",
            at = @At("HEAD"),
            require = 0)
    private static void mozzarella$countXiaonaoFallback(Player victim, boolean spawnBody,
            Player killer, ResourceLocation reason, CallbackInfo ci) {
        if (killer != null || !(victim instanceof ServerPlayer punished) || reason == null) {
            return;
        }
        if (!SHOT_INNOCENT.equals(reason.getPath())) {
            return;
        }
        XiaonaoPenalty.award(punished);
    }
}
