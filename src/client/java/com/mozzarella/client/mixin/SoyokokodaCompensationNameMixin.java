package com.mozzarella.client.mixin;

import com.mozzarella.role.SoyokokodaCompensationClientState;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 134 项：凑so 的技能栏改名——【隐匿行踪】在两种情况下换显示名。
 *
 * <ul>
 *   <li><b>【隐匿行踪·代偿】</b>：上一次射击没打死人，下一次使用就是代偿版
 *       （服务端状态变化时单发本人 {@code SoyokokodaCompensationPayload}，
 *       本地账本 {@link SoyokokodaCompensationClientState}）。</li>
 *   <li><b>【隐匿行踪·急行】</b>：正被自己的高亮照着的时候（口径："高亮期间显示为急行，
 *       实际效果无变化"）。高亮本体就是服务端挂的原版发光效果，客户端直接看自己身上有没有
 *       {@code GLOWING} 即可，不必再多一个包。</li>
 * </ul>
 *
 * <p><b>优先级</b>：代偿高于急行——两个都成立时显示【隐匿行踪·代偿】。</p>
 *
 * <p>只对本地的<b>普通凑so</b>生效；亡命凑so 的急行窗口有它自己的换键 mixin
 * （{@code LooseHasteWindowNameMixin}，换的是另一个键）。</p>
 */
@Mixin(value = RoleSkill.Definition.class, remap = false)
public class SoyokokodaCompensationNameMixin {

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$soyokokodaNameKey(CallbackInfoReturnable<String> cir) {
        if (!"skill.mozzarella.bad_soyokokoda.vanish".equals(cir.getReturnValue())) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return;
        }
        SRERole role = SREClient.gameComponent.getRole(client.player);
        if (role == null || !com.mozzarella.role.BadSoyokokodaRole.isBadSoyokokoda(role)) {
            return; // 亡命凑so 走它自己那份换键
        }
        if (SoyokokodaCompensationClientState.isArmed(client.player.getUUID())) {
            cir.setReturnValue("skill.mozzarella.bad_soyokokoda.vanish_compensation");
            return;
        }
        if (client.player.hasEffect(MobEffects.GLOWING)) {
            cir.setReturnValue("skill.mozzarella.bad_soyokokoda.vanish_sprint");
        }
    }
}
