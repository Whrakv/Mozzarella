package com.mozzarella.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.ToIntFunction;

/** Completes an exhausted team draw without adding the base role to its weighted pool. */
public final class RoleSlotFallback {
    private RoleSlotFallback() { }

    public static <T> List<T> fill(List<T> selected, int requested, T fallback,
            ToIntFunction<? super T> occupiedSlots, BooleanSupplier fallbackEnabled) {
        long reserved = 0;
        for (T role : selected) {
            // A zero-slot role still used one draw. The host separately draws its replacement;
            // counting it here again would fill that same slot twice.
            reserved += Math.max(1, occupiedSlots.applyAsInt(role));
        }
        long missing = (long) requested - reserved;
        if (missing <= 0 || !fallbackEnabled.getAsBoolean()) {
            return selected;
        }
        List<T> result = new ArrayList<>(selected);
        for (long i = 0; i < missing; i++) {
            result.add(fallback);
        }
        return result;
    }
}
