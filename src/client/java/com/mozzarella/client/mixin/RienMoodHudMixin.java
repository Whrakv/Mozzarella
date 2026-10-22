package com.mozzarella.client.mixin;

import com.mozzarella.role.rien.RienLogic;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "io.wifi.starrailexpress.client.gui.HudMoodRenderer", remap = false)
public abstract class RienMoodHudMixin {
    @Redirect(method = "renderHud", at = @At(value = "INVOKE", target = "Lio/wifi/starrailexpress/api/SRERole;getMoodType()Lio/wifi/starrailexpress/api/SRERole$MoodType;"), require = 2)
    private static SRERole.MoodType mozzarella$rienMood(SRERole role) {
        return RienLogic.karma(Minecraft.getInstance().player) >= 15 ? SRERole.MoodType.REAL : role.getMoodType();
    }
}
