package com.mozzarella.client.mixin;

import java.util.UUID;

import com.mozzarella.client.FakerDummyActiveState;
import com.mozzarella.client.SaekiMiriaLockState;
import com.mozzarella.role.JudasShadowClientState;

import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 143：技能被外部条件锁死时，技能栏把名字改显示为「暂无法使用」。
 *
 * <p>宿主技能栏（{@code UnifiedSkillHud}）逐帧取 {@code nameKey()} 做翻译，这里在
 * RETURN 上换键即可实时生效，判定各自独立：</p>
 * <ul>
 *   <li>{@code skill.mozzarella.miria.swap}（佐伯米莉亚【魔法·互换】）：互换进行中且
 *       本地玩家是<b>发起方</b>（原米莉亚）——此刻技能对他人不可用，只能由被换方按键收场；
 *       或本地玩家已卷入<b>永久锁定</b>（1.13.0.6：身份永久锁定后技能名由「互换」改为
 *       「——」）；</li>
 *   <li>{@code skill.mozzarella.faker.forge}（伪造家【伪造】）：场上还有属于<b>本机
 *       伪造家自己</b>的假人——{@code requestSpawn} 已被服务端拦死；</li>
 *   <li>{@code skill.mozzarella.judas.shadow_toggle}（堕化犹大【遁影】，Bug 190）：
 *       正在<b>右键蓄力</b>遁影中——此时技能键应禁用（不能用来收尾），只能松开右键结束，
 *       显示「暂无法使用」，蓄力结束自动复原。区分：技能键遁影（toggleHold 在案）不受影响。</li>
 * </ul>
 *
 * <p>状态分别由 {@code SaekiMiriaLockPayload} / {@code FakerDummyActivePayload} /
 * {@code JudasShadowClientState}（广播自服务端）提供。</p>
 */
@Mixin(value = RoleSkill.Definition.class, remap = false)
public class SkillUnusableNameMixin {

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$unusableNameKey(CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        if ("skill.mozzarella.miria.swap".equals(original)
                && (SaekiMiriaLockState.isLocalInitiatorLocked()
                        || SaekiMiriaLockState.isLocalPermanentLocked())) {
            cir.setReturnValue("skill.mozzarella.miria.swap.unusable");
            return;
        }
        if ("skill.mozzarella.faker.forge".equals(original)
                && FakerDummyActiveState.isOwnDummyActive()) {
            cir.setReturnValue("skill.mozzarella.faker.forge.unusable");
            return;
        }
        if ("skill.mozzarella.judas.shadow_toggle".equals(original)
                && mozzarella$judasRightClickCharging()) {
            cir.setReturnValue("skill.mozzarella.judas.shadow_toggle.unusable");
        }
    }

    /** Bug 190：本地玩家是否正以<b>右键蓄力</b>进入遁影（在影且非技能键 toggle 假举刀）。 */
    private static boolean mozzarella$judasRightClickCharging() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return false;
        }
        UUID self = mc.player.getUUID();
        return JudasShadowClientState.isInShadow(self)
                && !JudasShadowClientState.isToggleHold(self);
    }
}
