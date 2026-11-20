package com.mozzarella.client.mixin;

import com.mozzarella.client.sherii.SheriiClientState;

import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 橘雪莉【怪力】的技能栏名字随力度变化：轻轻一拳 / 重拳出击 / 全力投掷。
 *
 * <p>照 {@code LooseHasteWindowNameMixin} 的路子，只影响本地玩家自己的技能栏。</p>
 */
@Mixin(value = RoleSkill.Definition.class, remap = false)
public class SheriiSkillNameMixin {

    private static final String FORCE_KEY = "skill.mozzarella.sherii.force";

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$sheriiName(CallbackInfoReturnable<String> cir) {
        if (!FORCE_KEY.equals(cir.getReturnValue())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        cir.setReturnValue(switch (SheriiClientState.mode()) {
            case 1 -> "skill.mozzarella.sherii.force_heavy";
            case 2 -> "skill.mozzarella.sherii.force_throw";
            default -> FORCE_KEY;
        });
    }
}
