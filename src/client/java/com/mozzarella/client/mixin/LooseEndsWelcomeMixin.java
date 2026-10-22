package com.mozzarella.client.mixin;

import com.mozzarella.role.LooseKoishiGameMode;
import com.mozzarella.role.LooseSoyokokodaGameMode;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 亡命模式欢迎文本（Bug 修复 53/65）：宿主对一切亡命徒模式统一显示
 * 「欢迎登车……亡命徒」；本模组两个亡命模式改为显示<b>各自模式名</b>的欢迎语
 * （宿主 {@code starrailexpress:loose_ends} 维持原样）。
 *
 * <p>实现：在 {@code RoundTextRenderer#renderHud} 的 TAIL 覆盖三个缓存文本字段
 * （{@code cachedWelcomeText/PremiseText/GoalText}）——缓存只在人数变化时重算，
 * 本帧渲染用旧值、下一帧起即显示自定义文本（一帧延迟可接受）；
 * <b>1.13.1.6：</b>宿主 4.4.0 正式版把宽度缓存字段
 * {@code cachedWelcomeWidth / cachedPremiseWidth / cachedGoalWidth} 删掉了，改成按文本内容
 * 缓存的 {@code textWidthCache}（文本一变即 miss 重算）。这里原本靠 {@code @Shadow} 同步那三个
 * 宽度（Bug 修复 65 的居中问题）——字段已不存在会让 mixin APPLY 失败
 * （{@code @Shadow field ... was not located}）直接崩，故整段移除；新架构下宽度无需手动同步。</p>
 */
@Mixin(io.wifi.starrailexpress.client.gui.RoundTextRenderer.class)
public abstract class LooseEndsWelcomeMixin {

    @Shadow
    private static Component cachedWelcomeText;

    @Shadow
    private static Component cachedPremiseText;

    @Shadow
    private static Component cachedGoalText;

    @Inject(method = "renderHud", at = @At("TAIL"))
    private static void mozzarella$looseWelcome(Font renderer, Minecraft client, LocalPlayer player,
            FakeGuiGraphics context, float partialTicks, CallbackInfo ci) {
        if (SREClient.gameComponent == null || SREClient.gameComponent.getGameMode() == null) {
            return;
        }
        var modeId = SREClient.gameComponent.getGameMode().identifier;
        String mode;
        if (LooseSoyokokodaGameMode.ID.equals(modeId)) {
            mode = "loose_soyokokoda";
        } else if (LooseKoishiGameMode.ID.equals(modeId)) {
            mode = "loose_koishi";
        } else {
            return; // 宿主亡命徒模式维持原样
        }
        cachedWelcomeText = Component.translatable("announcement.mozzarella." + mode + ".welcome");
        cachedPremiseText = Component.translatable("announcement.mozzarella." + mode + ".premise");
        cachedGoalText = Component.translatable("announcement.mozzarella." + mode + ".goal");
    }
}
