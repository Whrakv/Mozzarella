package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.util.RoleSlotFallback;
import io.wifi.starrailexpress.api.SRERole;
import java.util.List;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;

/** Base killer/vigilante roles are excluded by SRE's normal pool predicates. */
public final class BasicRoleFallback {
    private BasicRoleFallback() { }

    public static List<SRERole> select(RoleAssignmentPool pool, int count, SRERole fallback) {
        List<SRERole> selected = pool.selectRoles(count);
        List<SRERole> completed = RoleSlotFallback.fill(selected, count, fallback,
                SRERole::getOccupiedRoleCount, () -> !SREDisableManager.isRoleDisabled(fallback));
        if (completed != selected) {
            MozzarellaMod.LOGGER.info("[BasicRoleFallback] pool={} requested={} fallback={} added={}",
                    pool.getPoolName(), count, fallback.identifier(), completed.size() - selected.size());
        }
        return completed;
    }
}
