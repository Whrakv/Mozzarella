package com.mozzarella.client.mixin;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.JudasShadowClientState;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 遁影期间<b>强制疾跑</b>。
 *
 * <p>原版把"正在使用物品"和"疾跑"当成互斥的两件事，而遁影偏偏是靠<b>一直按住右键蓄力</b>
 * 撑起来的。原版为此设了两道墙：</p>
 * <ol>
 *   <li>{@code LocalPlayer#aiStep} 里那句 {@code if (isUsingItem() && !isPassenger())}，
 *       把移动输入直接乘 0.2；</li>
 *   <li>{@code canStartSprinting()} 里也直接写着 {@code isUsingItem()} 就不许起跑。</li>
 * </ol>
 *
 * <p><b>第一道墙宿主已经拆了</b>：{@code io.wifi.starrailexpress.mixin.client.items.ClientPlayerEntityMixin}
 * 用一条 {@code @ModifyExpressionValue} 把 {@code aiStep} 里那次 {@code isUsingItem()} 的返回值
 * 在<b>非大厅</b>（也就是对局中）一律改成 false，全场所有人都不吃这记减速。
 * 所以这里不必再去动那条指令——真去动了反而是两个注入器抢同一条指令。</p>
 *
 * <p>剩下的只有第二道。与其去拆 {@code canStartSprinting} 那一串前提（食物、失明、载具、鞘翅），
 * 不如在 {@code aiStep} 的末尾把疾跑<b>按上去</b>：那一句是这一趟里最后的话，前面谁关过都不作数。
 * 位置也正好——{@code LocalPlayer#tick} 是先 {@code super.tick()}（走完 aiStep）再
 * {@code sendPosition()}，所以本刻改的疾跑状态当刻就随 {@code ServerboundPlayerCommandPacket} 发出去。</p>
 *
 * <p>仍然看前进输入（阈值取原版 {@code hasEnoughImpulseToStartSprinting} 那个 0.8），
 * 站着不动时照常收回，免得他一直挂着疾跑状态。</p>
 *
 * <p>体力不用担心：疾跑时长由宿主 {@code PlayerEntityMixin#tmm$limitSprint} 按职业的
 * {@code getMaxSprintTime} 卡，犹大是杀手阵营、传的是 {@code Integer.MAX_VALUE}（无限），
 * 那条限制器直接 return；而且它挂在 {@code LivingEntity#aiStep} 的 HEAD 上，排在我们前面。</p>
 */
@Mixin(LocalPlayer.class)
public class JudasShadowSprintMixin {

    /** 与原版 {@code hasEnoughImpulseToStartSprinting} 同一个阈值。 */
    @Unique
    private static final float SPRINT_IMPULSE = 0.8F;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void mozzarella$forceShadowSprint(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (!MozzarellaConfig.get().judasShadowForceSprint
                || !JudasShadowClientState.isInShadow(self.getUUID())) {
            return;
        }
        boolean running = self.input.forwardImpulse >= SPRINT_IMPULSE;
        if (running != self.isSprinting()) {
            self.setSprinting(running);
        }
    }
}
