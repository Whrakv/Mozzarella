package com.mozzarella.client.mixin;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 疯魔模式下将命运少女技能名从"宿命回响"改为"死亡回响"。 */
@Mixin(RoleSkill.Definition.class)
public class HaiqingSkillNameMixin {

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true)
    private void mozzarella$frenzyNameKey(CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        if (!"skill.mozzarella.haiqing.destiny_echo".equals(original)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        var ability = SREAbilityPlayerComponent.KEY.get(client.player);
        if (ability.status != 1) {
            return;
        }
        cir.setReturnValue("skill.mozzarella.haiqing.destiny_echo_frenzy");
    }
}
