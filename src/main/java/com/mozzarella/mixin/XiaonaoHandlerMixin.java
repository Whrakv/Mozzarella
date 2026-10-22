package com.mozzarella.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mozzarella.scoreboard.XiaonaoPenalty;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 第 237 项（用户 2026/10/1）：<b>小脑惩罚 +1 的主钩子</b>。
 *
 * <p>挂点：宿主 {@code org.agmas.noellesroles.init.XiaoNaoHandler} 里那个事件监听 lambda
 * （{@code lambda$registerEvent$0(ServerPlayer victim, ServerPlayer killer, boolean isInnocent,
 * ResourceLocation deathReason)}）中<b>唯一一次</b>
 * {@code GameUtils.killPlayer(killer, true, null, shot_innocent)} 调用上——
 * 也就是源码里 {@code if (isXiaonao) { … }` 里面那一行（宿主 4.4.4 的
 * {@code XiaoNaoHandler.java:101}）。</p>
 *
 * <p>为什么挂这里：宿主把"这次算不算小脑惩罚"（{@code isXiaonao}，由
 * {@code isXiaoNaoReason(deathReason)} 加几个特例算出）判完之后，唯一的副作用就是处死凶手；
 * 挂在这次调用上等于"判定成立时记一次"，不需要我们复刻它那一长串判断。
 * 宿主另一支（杀手阵营互相误杀）只调 {@code TeamKillViolationHandler.handle}、不处死，
 * 因此不会走到这里——不会被误算。</p>
 *
 * <p>{@code require = 0}：宿主将来重命名这个 lambda（它是个合成方法名，宿主改代码就会变）时
 * 这条注入会静默失效；为此 {@link XiaonaoGameUtilsMixin} 还挂了一条兜底钩子，
 * 两条同时命中时 {@link XiaonaoPenalty#award} 内部按 tick 去重，只会 +1 一次。</p>
 */
@Mixin(value = org.agmas.noellesroles.init.XiaoNaoHandler.class)
public class XiaonaoHandlerMixin {

    @Inject(
            method = "lambda$registerEvent$0(Lnet/minecraft/server/level/ServerPlayer;"
                    + "Lnet/minecraft/server/level/ServerPlayer;Z"
                    + "Lnet/minecraft/resources/ResourceLocation;)V",
            at = @At(value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/game/GameUtils;killPlayer("
                            + "Lnet/minecraft/world/entity/player/Player;Z"
                            + "Lnet/minecraft/world/entity/player/Player;"
                            + "Lnet/minecraft/resources/ResourceLocation;)V"),
            require = 0)
    private static void mozzarella$countXiaonaoPenalty(ServerPlayer victim, ServerPlayer killer,
            boolean isInnocent, ResourceLocation deathReason, CallbackInfo ci) {
        // 走到这里 = 宿主已判定"这是小脑惩罚"、正在处死那名凶手（killer）
        XiaonaoPenalty.award(killer);
    }
}
