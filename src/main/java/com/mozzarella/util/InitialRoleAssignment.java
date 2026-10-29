package com.mozzarella.util;

/** Tracks the player whose initial role-assignment event is being dispatched. */
public final class InitialRoleAssignment {
    private static final ThreadLocal<Object> PLAYER = new ThreadLocal<>();
    private InitialRoleAssignment() { }

    public static void run(Object player, Runnable action) {
        Object previous = PLAYER.get();
        PLAYER.set(player);
        try { action.run(); }
        finally {
            if (previous == null) PLAYER.remove();
            else PLAYER.set(previous);
        }
    }

    public static boolean isAssigning(Object player) {
        return player != null && PLAYER.get() == player;
    }
}
