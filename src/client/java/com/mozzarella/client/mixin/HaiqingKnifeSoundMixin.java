package com.mozzarella.client.mixin;

import com.mozzarella.client.HaiqingKnifeLockTracker;

import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 命运少女【创伤模式】（蓝刀）的刀音效静音（Bug 修复 38，1.13.0.7 复核）。
 *
 * <p>创伤模式下她的刀<b>举起与命中均无声、全服无人可闻（含她自己）</b>：
 * <ul>
 *   <li><b>服务端</b>（{@code HaiqingTraumaKnifeSoundMixin}）在广播源头掐掉
 *       prepare/stab——其他玩家的耳朵由服务端管；</li>
 *   <li><b>这里</b>兜底她自己客户端上的<b>本地预测音</b>（物品 use 的客户端本地播放
 *       不经服务端），按音效位置离本地玩家很近（≈自己手里那把刀）的
 *       {@code item.knife.prepare / item.knife.stab} 静音。</li>
 * </ul>
 * 击杀模式（红刀，{@code isLocked() == false}）不静音，她自己照常能听到自己的刀声。</p>
 */
@Mixin(SoundEngine.class)
public class HaiqingKnifeSoundMixin {

    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$muteTraumaKnife(SoundInstance instance, CallbackInfo ci) {
        if (!HaiqingKnifeLockTracker.isLocked()) {
            return; // 不在创伤模式（击杀模式/红刀）：不静音
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) {
            return;
        }
        ResourceLocation loc = instance.getLocation();
        boolean knifeSound = loc.equals(TMMSounds.ITEM_KNIFE_PREPARE.getLocation())
                || loc.equals(TMMSounds.ITEM_KNIFE_STAB.getLocation());
        if (!knifeSound) {
            return;
        }
        // 只静音"自己手里那把刀"发出的声音（音效位置 ≈ 玩家位置）
        double dx = instance.getX() - mc.player.getX();
        double dy = instance.getY() - (mc.player.getY() + mc.player.getEyeHeight() * 0.5);
        double dz = instance.getZ() - mc.player.getZ();
        if (dx * dx + dy * dy + dz * dz < 2.25) {
            // 诊断日志降到 debug（原 1.13.0.7 定位用），并且只在真要静音时才拼字符串
            if (com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
                net.minecraft.client.player.LocalPlayer lp = mc.player;
                com.mozzarella.MozzarellaMod.LOGGER.debug(
                        "[HaiqingKnifeDBG] 客户端静音本地刀声: 音效={}, 距本地={}, 玩家={}",
                        loc, Math.sqrt(dx * dx + dy * dy + dz * dz),
                        lp == null ? "?" : lp.getName().getString());
            }
            ci.cancel();
        }
    }
}
