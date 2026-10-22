package com.mozzarella.role;

/** Regression cases for both synchronous and deferred host death settlement. */
public final class SniperCompensationStateTest {
    public static void main(String[] args) {
        SniperCompensationState state = new SniperCompensationState();
        check(!state.isReady(), "A new round must not start with compensation");

        state.beginShot();
        state.finishShot();
        check(state.isReady(), "A missed shot must arm compensation");
        state.consume();
        check(!state.isReady(), "Using compensation must consume it");

        state.beginShot();
        state.confirmKill();
        state.finishShot();
        check(!state.isReady(), "A kill confirmed inside the attack must allow normal haste");

        state.beginShot();
        state.finishShot();
        state.confirmKill();
        check(!state.isReady(), "A deferred kill must undo the provisional miss result");

        state.beginShot();
        state.finishShot();
        check(state.isReady(), "A later shielded/immune hit must not reuse the previous kill");
        state.beginShot();
        state.confirmKill();
        state.finishShot();
        check(!state.isReady(), "A successful shot must clear an earlier missed shot");

        state.beginShot();
        state.confirmKill();
        state.confirmKill();
        state.finishShot();
        check(!state.isReady(), "Penetrating and explosive multi-kills must not arm compensation");

        state.beginShot();
        state.finishShot();
        state.confirmKill();
        check(!state.isReady(), "A kill with another weapon also clears compensation");

        SniperCompensationState secondPlayer = new SniperCompensationState();
        secondPlayer.beginShot();
        secondPlayer.finishShot();
        check(secondPlayer.isReady() && !state.isReady(), "Players must have independent outcomes");
        System.out.println("Sniper compensation: 10 regression checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
