package com.mozzarella.client.mixin;

import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.config.MozzarellaConfig;
import io.wifi.starrailexpress.api.RoleSkill;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep the host's bottom-right layout, with the shared Rien cooldown progress. */
@Mixin(targets = "org.agmas.noellesroles.client.hud.UnifiedSkillHud", remap = false)
public abstract class RienSkillHudMixin {
    @Redirect(method = "lambda$register$1", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/api/RoleSkill$Definition;cooldownTicks()I"), require = 2)
    private static int mozzarella$rienSharedCooldown(RoleSkill.Definition skill) {
        return skill.id().equals(RienLogic.TARGET_SKILL) || skill.id().equals(RienLogic.WEAPON_SKILL)
                ? Math.max(0, MozzarellaConfig.get().rienSkillCooldownSeconds) * 20 : skill.cooldownTicks();
    }
}
