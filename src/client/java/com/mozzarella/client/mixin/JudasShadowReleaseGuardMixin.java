package com.mozzarella.client.mixin;

import com.mozzarella.item.ModItems;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug 修复 183（与 169 配套的客户端半场）：拦掉「技能键遁影期间客户端没按住右键」的本地松手。
 *
 * <p>原版 {@code Minecraft.handleKeybinds} 每 tick 检查「本地正在使用物品而右键没按住」，
 * 一旦成立就调 {@code MultiPlayerGameMode.releaseUsingItem}：本地先清 {@code startedUsingItem}
 * （第一人称举刀立刻没了），再向服务端发 {@code RELEASE_USE_ITEM}。技能键遁影的假举刀是服务端
 * 顶的 flag，玩家自始至终没按右键，于是这条原版路径成了 Bug 183 的元凶——169 在服务端把
 * RELEASE 吞掉只能保证 flag 稳定，救不了客户端本地已经完成的松手。</p>
 *
 * <p>守卫：本地处于遁影镜像 + 主手是刺刀时——</p>
 * <ul>
 *   <li>技能键模式（{@code toggleHold} 在案）：吞掉，保持举刀；</li>
 *   <li>右键蓄力模式：只要<b>右键物理上仍按着</b>（GLFW 直查，{@link com.mozzarella.client.RawKeyState}）就吞掉——
 *       该 release 必来自外来调用方（宿主技能键），不可能是原版松手（原版只在 keyUse 松开时
 *       才走到 release）；右键真实松开（物理键抬起）→ 照常放行收尾。</li>
 * </ul>
 *
 * <p><b>Bug 194（1.12.2.24 修订）：去掉旧版「手上是否还在使用刺刀」的前置条件</b>——实测
 * 宿主技能键按下时先清了本地使用状态（举刀立刻放下）再调本方法，旧条件在这时恰好失效、
 * 把这条 release 放行到服务端，右键遁影因此被技能键结束。现在只认「遁影 + 主手刺刀 + 右键
 * 仍按着」，与本地使用状态无关：主手换成别的物品（mainBayonet=false）才放行，不卡其他使用。</p>
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class JudasShadowReleaseGuardMixin {

    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void mozzarella$swallowReleaseWhileToggleHold(Player player, CallbackInfo ci) {
        if (!(player instanceof LocalPlayer local)) {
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
        // Bug 194：以「物理按键状态」为准——keyUse.isDown() 是事件驱动的缓存字段，鼠标右键按住时
        // 再按另一个鼠标键（技能键在鼠标侧键）原版 MouseHandler 状态会失真/被改写，缓存可能撒谎；
        // GLFW 直查才是真相（RawKeyState）。
        boolean rmbStillDown = com.mozzarella.client.RawKeyState.isDown(
                Minecraft.getInstance().options.keyUse);
        // 诊断日志降到 debug（原 Bug194 定位用）
        if (com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
            com.mozzarella.MozzarellaMod.LOGGER.debug(
                    "[Bug194X-C] MultiPlayerGameMode.releaseUsingItem 遁影中: toggleHold={} rmbRaw={} → {}",
                    toggleHold, rmbStillDown, toggleHold || rmbStillDown ? "吞掉" : "放行");
        }
        if (toggleHold || rmbStillDown) {
            ci.cancel();
        }
    }
}
