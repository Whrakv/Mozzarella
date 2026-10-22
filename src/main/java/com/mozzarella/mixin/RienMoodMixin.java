package com.mozzarella.mixin;

import com.mozzarella.role.rien.RienLogic;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Mood type is per-player; never mutate the shared role singleton. */
@Mixin(value = SREPlayerMoodComponent.class, remap = false)
public abstract class RienMoodMixin {
    @Redirect(method = {"getMood", "setMood", "addMood"}, at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/api/SRERole;getMoodType()Lio/wifi/starrailexpress/api/SRERole$MoodType;"), require = 3)
    private SRERole.MoodType mozzarella$rienMood(SRERole role) {
        return RienLogic.karma(((SREPlayerMoodComponent) (Object) this).getPlayer()) >= 15 ? SRERole.MoodType.REAL : role.getMoodType();
    }
}
