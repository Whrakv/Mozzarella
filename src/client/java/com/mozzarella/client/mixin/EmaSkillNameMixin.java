package com.mozzarella.client.mixin;

import com.mozzarella.client.ema.EmaClientState;

import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 阶段③技能改名：技能栏把「体力汲取」换成「魔女杀手」；用掉之后换成「魔女杀手（已使用）」。
 *
 * <p>照 {@code LooseHasteWindowNameMixin} 的老路子：技能栏逐帧取 {@code nameKey()} 翻译，
 * RETURN 上换键立即生效；只影响本地玩家自己的技能栏。</p>
 */
@Mixin(value = RoleSkill.Definition.class, remap = false)
public class EmaSkillNameMixin {

    private static final String DRAIN_KEY = "skill.mozzarella.ema.drain";

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$emaSkillName(CallbackInfoReturnable<String> cir) {
        if (!DRAIN_KEY.equals(cir.getReturnValue())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !EmaClientState.active() || EmaClientState.stage() < 3) {
            return;
        }
        cir.setReturnValue(EmaClientState.stage3Used()
                ? "skill.mozzarella.ema.witch_used"
                : "skill.mozzarella.ema.witch_killer");
    }
}
