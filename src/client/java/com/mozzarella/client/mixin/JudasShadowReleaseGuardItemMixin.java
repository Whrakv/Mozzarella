package com.mozzarella.client.mixin;

import com.mozzarella.item.ModItems;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug 194（终版兜底）：宿主技能键按下可能绕过 {@code MultiPlayerGameMode.releaseUsingItem}
 * 直接调 {@code LivingEntity#releaseUsingItem}（或直接发包取消当前使用）——只拦
 * MultiPlayerGameMode 挡不全。这里在<b>更底层</b>再拦一道（仅客户端生效）：
 * 本地玩家处于遁影且主手是刺刀时——
 * <ul>
 *   <li>技能键模式（toggleHold 在案）：吞掉（183，保持举刀）；</li>
 *   <li>右键蓄力模式：只要<b>右键物理上仍按着</b>（GLFW 直查，{@link com.mozzarella.client.RawKeyState}）就吞掉——
 *       该 release 必来自外来调用方（宿主技能键），不可能是原版松手（原版只在 keyUse 松开时
 *       才走到 release）；右键真实松开（物理键抬起）→ 照常放行收尾。</li>
 * </ul>
 * <p><b>Bug 194（1.12.2.24 修订）：同 {@code JudasShadowReleaseGuardMixin}——去掉与本地使用
 * 状态挂钩的旧条件（宿主的调用顺序是「先清使用状态、再调 release」，旧条件恰好被绕过）。</b></p>
 * 服务端真实松手路径不受影响。
 */
@Mixin(LivingEntity.class)
public class JudasShadowReleaseGuardItemMixin {

    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void mozzarella$swallowHostReleaseWhileShadow(CallbackInfo ci) {
        if (!((Object) this instanceof LocalPlayer local)) {
            return;
        }
        if (!JudasShadowClientState.isInShadow(local.getUUID())) {
            return;
        }
        boolean mainBayonet = local.getMainHandItem().is(ModItems.SHADOW_BAYONET);
        if (!mainBayonet) {
            return;
        }
        boolean toggleHold = JudasShadowClientState.isToggleHold(local.getUUID());
        // Bug 194：以「物理按键状态」为准（GLFW 直查，见 RawKeyState）——
        // keyUse.isDown() 缓存字段在「右键 + 另一个鼠标键」场景会失真。
        boolean rmbStillDown = com.mozzarella.client.RawKeyState.isDown(
                Minecraft.getInstance().options.keyUse);
        // 诊断日志降到 debug（原 Bug194 定位用）
        if (com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
            com.mozzarella.MozzarellaMod.LOGGER.debug(
                    "[Bug194X-C] LivingEntity.releaseUsingItem 遁影中: toggleHold={} rmbRaw={} → {}",
                    toggleHold, rmbStillDown, toggleHold || rmbStillDown ? "吞掉" : "放行");
        }
        if (toggleHold || rmbStillDown) {
            ci.cancel();
        }
    }
}
