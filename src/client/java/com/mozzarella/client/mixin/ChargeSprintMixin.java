package com.mozzarella.client.mixin;

import io.wifi.starrailexpress.api.ChargeableItemRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 右键蓄力时的疾跑行为（Bug 修复 55/62/63 + 104 + <b>本次 Hold 模式修正</b>）。
 *
 * <h3>原版到底会做什么（已按 1.21.1 字节码核对）</h3>
 * <ul>
 *   <li>{@code LocalPlayer#aiStep} 里"正在使用物品"那一段（{@code if (isUsingItem() && !isPassenger())}）
 *       只做两件事：移动输入乘 0.2、清 {@code sprintTriggerTime}。<b>它不收回疾跑。</b>
 *       而且宿主的 {@code io.wifi.starrailexpress.mixin.client.items.ClientPlayerEntityMixin} 已经用
 *       {@code @ModifyExpressionValue} 在对局中把这段整个短路掉了。</li>
 *   <li>真正决定"疾跑要不要收"的那一段（{@code if (isSprinting()) {...}}）只看前进输入、碰撞、水——
 *       <b>与 {@code isUsingItem} 毫无关系</b>。所以松手后只要还在前进，原版本来就保持疾跑
 *       （这正是"疾跑：按住"模式松键仍保持疾跑的原因）。</li>
 *   <li>唯一挡住蓄力中起跑的是 {@code canStartSprinting()} 里那句 {@code isUsingItem()}
 *       （它在<b>另一个方法</b>里，宿主那条 {@code @ModifyExpressionValue} 只改 {@code aiStep} 内部的调用，改不到它）。</li>
 * </ul>
 *
 * <h3>本次修正（用户裁定）</h3>
 * <p>旧实现把 {@code keySprint.isDown()} 也算进判据：
 * {@code running = sprintKey && forward}。于是"按住疾跑键跑起来 → 松键（原版保持疾跑）→ 右键蓄力"
 * 这条路上，蓄力第一 tick 就因为键已松开而 {@code setSprinting(false)}，把疾跑重置成走路，
 * 玩家得重新按一次疾跑键——这就是本次要修的现象。</p>
 *
 * <p>现在改成<b>只补那一道被挡住的闸，绝不主动收回</b>：</p>
 * <ol>
 *   <li><b>已经在疾跑 → 一个字都不动</b>，保持交给原版（所以松键也照样保持，与"疾跑：切换"模式表现一致）；</li>
 *   <li>没在疾跑时，只有玩家<b>确实按着疾跑键且真的在前进</b>，才补一次起跑
 *       （绕开 {@code canStartSprinting} 的 {@code isUsingItem} 闸）；</li>
 *   <li>只前进不按疾跑键 = 走路。<b>仍然不是强制疾跑</b>，站着不动也不会挂疾跑状态。</li>
 * </ol>
 *
 * <h3>覆盖范围</h3>
 * <p>判据用宿主公开的 {@link ChargeableItemRegistry#isChargeableStack}，因此宿主的
 * 刀（{@code KNIFE} / {@code THROWING_KNIFE} / {@code STALKER_KNIFE}）、毒针（{@code TOXIN}）、
 * 各种手雷（{@code GRENADE} 系列）与 mozzarella 自己的大剑、刺刀、命运指引
 * （都 implements/注册为 {@code ChargeableItem}）一视同仁；吃食物之类<b>不是</b>蓄力的使用动作不受影响
 * （旧实现靠"剩余时长 &gt; 40 tick"猜，短蓄力会漏、长食物会误伤）。</p>
 */
@Mixin(LocalPlayer.class)
public class ChargeSprintMixin {

    /** 与原版 {@code hasEnoughImpulseToStartSprinting} 同一个前进量阈值。 */
    @Unique
    private static final float SPRINT_IMPULSE = 0.8F;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void mozzarella$chargeSprintByKey(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (!self.isUsingItem()) {
            return;
        }
        ItemStack using = self.getUseItem();
        if (!ChargeableItemRegistry.isChargeableStack(using)) {
            return;
        }
        // 已在疾跑：不干预。原版的收回条件只看前进/碰撞/水，松键保持是原版行为，
        // 这里若再按疾跑键去"对齐"，反而会在 Hold 模式松键时把疾跑收掉。
        if (self.isSprinting()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) {
            return;
        }
        // 没在疾跑：只有"按着疾跑键 + 真的在前进"才补这一次起跑（不做强制疾跑）。
        if (mc.options.keySprint.isDown() && self.input.forwardImpulse >= SPRINT_IMPULSE) {
            self.setSprinting(true);
        }
    }
}
