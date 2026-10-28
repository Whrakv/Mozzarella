package com.mozzarella.mixin;

import com.mozzarella.role.BasicRoleFallback;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.game.modes.SREMurderGameMode;
import java.util.List;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fill each team's missing slots before SRE combines roles and fills its final gaps with civilians.
 * Keep the fallback outside the random pools so normal role probabilities stay unchanged.
 */
@Mixin(value = SREMurderGameMode.class, remap = false)
public abstract class BasicRoleFallbackMixin {
    @Unique
    private static final String DRAW_ROLES = "getAllRoles(IIIIILorg/agmas/harpymodloader/modded_murder/RoleAssignmentPool;"
            + "Lorg/agmas/harpymodloader/modded_murder/RoleAssignmentPool;"
            + "Lorg/agmas/harpymodloader/modded_murder/RoleAssignmentPool;"
            + "Lorg/agmas/harpymodloader/modded_murder/RoleAssignmentPool;ZLjava/util/List;I)Ljava/util/List;";
    @Unique
    private static final String SELECT = "Lorg/agmas/harpymodloader/modded_murder/RoleAssignmentPool;"
            + "selectRoles(I)Ljava/util/List;";

    @Redirect(method = DRAW_ROLES,
            at = @At(value = "INVOKE", target = SELECT, ordinal = 0), require = 1)
    private static List<SRERole> mozzarella$fillKillers(RoleAssignmentPool pool, int count) {
        return BasicRoleFallback.select(pool, count, TMMRoles.KILLER);
    }

    @Redirect(method = DRAW_ROLES,
            at = @At(value = "INVOKE", target = SELECT, ordinal = 1), require = 1)
    private static List<SRERole> mozzarella$fillVigilantes(RoleAssignmentPool pool, int count) {
        return BasicRoleFallback.select(pool, count, TMMRoles.VIGILANTE);
    }

    @Redirect(method = DRAW_ROLES,
            at = @At(value = "INVOKE", target = SELECT, ordinal = 3), require = 1)
    private static List<SRERole> mozzarella$fillZeroSlotKillerReplacements(RoleAssignmentPool pool, int count) {
        return BasicRoleFallback.select(pool, count, TMMRoles.KILLER);
    }

    @Redirect(method = DRAW_ROLES,
            at = @At(value = "INVOKE", target = SELECT, ordinal = 4), require = 1)
    private static List<SRERole> mozzarella$fillZeroSlotVigilanteReplacements(RoleAssignmentPool pool, int count) {
        return BasicRoleFallback.select(pool, count, TMMRoles.VIGILANTE);
    }
}
