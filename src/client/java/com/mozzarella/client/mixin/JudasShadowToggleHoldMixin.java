package com.mozzarella.client.mixin;

import java.util.UUID;

import com.mozzarella.item.ModItems;
import com.mozzarella.mixin.LivingEntityUseItemAccessor;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug 修复 183：技能键遁影的第一人称举刀只闪一下就永久放下。
 *
 * <p><b>根因</b>（javap 证据见 build/research/bug183）：技能键进遁影时，服务端
 * {@code enterShadowToggle} 只置了 usingItem 的 entity flag；flag 同步到本地后
 * {@code LocalPlayer.onSyncedDataUpdated} 会以「回声」方式调用 {@code LocalPlayer.startUsingItem}
 * 把本地镜像顶起来（{@code startedUsingItem = true}），第一人称这才举起刺刀。但原版的
 * {@code Minecraft.handleKeybinds} 每 tick 检查「{@code startedUsingItem} 为真而右键没按住」——
 * 技能键模式根本没按右键，于是立刻走 {@code MultiPlayerGameMode.releaseUsingItem} 把本地镜像清掉。
 * 之后服务端 flag 恒定不变（169 的服务端吞 RELEASE 反而让 flag 不再翻转），entity data 只在
 * <b>值变化</b>时发包，客户端再也不会收到第二次回声 → 举刀只出现一次。</p>
 *
 * <p><b>修法</b>（纯客户端状态层，不做服务端每 tick 翻转）：</p>
 * <ol>
 *   <li>识别「服务端主动顶起的假举刀」：本地 {@code startUsingItem} 不是由按右键驱动时记
 *       {@code toggleHold}（见 {@link JudasShadowClientState#isToggleHold}）。右键蓄力模式
 *       永远是按键驱动，不会误记。</li>
 *   <li>每 tick 稳住镜像：处于「技能键遁影 + 主手刺刀」时，若本地镜像被原版机制清掉就重新
 *       顶上（{@code startUsingItem} 客户端版本只设字段、不置 flag、不发包）；并把本地
 *       {@code useItemRemaining} 钉在 0 以上——第一人称 {@code renderArmWithItem} 的举刀分支
 *       要求 {@code isUsingItem() && getUseItemRemainingTicks() > 0}，穿人加成把遁影顶长后，
 *       本地 100 tick 的自然倒计时会在服务端强制收尾前先归零。</li>
 * </ol>
 *
 * <p>松手收尾（右键模式）与到点/技能键/死亡收尾（技能键模式）都由服务端 flag 回落驱动，
 * 不受影响；真正拦截本地松手的守卫在 {@code JudasShadowReleaseGuardMixin}。</p>
 */
@Mixin(LocalPlayer.class)
public abstract class JudasShadowToggleHoldMixin {

    /**
     * 服务端假举刀的回声识别：{@code LocalPlayer.startUsingItem} 会被两类来源调用——
     * 本地真的按了右键（键在按下状态）与服务端 flag 同步/遁影广播的回声（键未按下）。
     * 只有后者意味着「这次遁影是技能键开关模式」，记入客户端状态。
     */
    @Inject(method = "startUsingItem", at = @At("HEAD"))
    private void mozzarella$markServerInitiatedHold(InteractionHand hand, CallbackInfo ci) {
        // Bug 194：同样改用物理按键状态——右键（鼠标）+ 技能键（另一个鼠标键）时，
        // keyUse.isDown() 缓存可能失真，会把右键模式的回声误记成技能键模式。
        if (com.mozzarella.client.RawKeyState.isDown(Minecraft.getInstance().options.keyUse)) {
            return;
        }
        LocalPlayer self = (LocalPlayer) (Object) this;
        JudasShadowClientState.setToggleHold(self.getUUID(), true);
    }

    /**
     * 每 tick 稳住技能键遁影的举刀镜像：本地镜像掉了就补；本地倒计时要见底了（穿人加成把
     * 服务端时长顶长、而本地倒计时是按进影那一刻 {@code getUseDuration} 定死的）就把剩余时长
     * 钉回 20 tick，保证 {@code renderArmWithItem} 的举刀分支一直成立。
     *
     * <p><b>Bug 194（1.12.2.24 起同时覆盖右键蓄力模式）</b>：右键蓄力中按技能键会以
     * 「先清本地使用状态、再调 release」的顺序打断举刀（release 已被守卫吞掉，但姿态已经被清，
     * 表现为「遁影没结束、右手却放下了」）。这里在右键模式同样补上：只要右键仍按着、遁影未结束、
     * 主手是刺刀，就把本地使用状态重新顶上，姿态秒回；真实松开右键（keyUse 松开）或收尾后的
     * 物品冷却（finishShadow 会挂刺刀冷却）都会让本方法静默放行，不与正常收尾打架。</p>
     */
    @Inject(method = "tick", at = @At("TAIL"))
    private void mozzarella$keepToggleHoldPose(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        UUID id = self.getUUID();
        if (!JudasShadowClientState.isInShadow(id)) {
            return;
        }
        boolean toggleHold = JudasShadowClientState.isToggleHold(id);
        if (!toggleHold && !com.mozzarella.client.RawKeyState.isDown(
                Minecraft.getInstance().options.keyUse)) {
            // 右键模式且右键物理上已松开：真实松手，由原版 release 路径收尾，这里不动。
            return;
        }
        if (!self.getMainHandItem().is(ModItems.SHADOW_BAYONET)) {
            // 切换物品栏等场景：主手不在刺刀上就不强举，切回来时由下方重新顶上。
            return;
        }
        if (self.getCooldowns().isOnCooldown(ModItems.SHADOW_BAYONET)) {
            // 收尾已完成（finishShadow 挂刺刀冷却）：遁影结束广播在途，不抢姿态。
            return;
        }
        if (!self.isUsingItem()) {
            // 本地镜像被原版「没按右键就松手」机制/宿主技能键附带调用清掉后重新顶上
            // （不再等下一次 flag 发包）。右键模式下这正是 Bug 194 的姿态修复。
            // 注意：startUsingItem 只可靠地置回 startedUsingItem——服务端 using flag 往往仍为
            // true，LivingEntity.startUsingItem 会拒绝重写 useItem/剩余；所以 useItem 与剩余
            // 用 accessor 一并盖回（与主手刺刀一致），保证 renderArmWithItem 举刀分支成立。
            // 诊断日志降到 debug（原 Bug194 定位用）：本分支每 tick 都可能命中，默认级别不落盘
            if (com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
                com.mozzarella.MozzarellaMod.LOGGER.debug(
                        "[Bug194X-C] 举刀姿态被清，重新顶上（toggleHold={}）", toggleHold);
            }
            self.startUsingItem(InteractionHand.MAIN_HAND);
            ((LivingEntityUseItemAccessor) self).mozzarella$setUseItem(self.getMainHandItem());
            ((LivingEntityUseItemAccessor) self).mozzarella$setUseItemRemaining(
                    Math.max(20, self.getMainHandItem().getUseDuration(self)));
            return;
        }
        if (!self.getUseItem().is(ModItems.SHADOW_BAYONET)) {
            return;
        }
        if (self.getUseItemRemainingTicks() <= 20) {
            ((LivingEntityUseItemAccessor) self).mozzarella$setUseItemRemaining(20);
        }
    }
}
