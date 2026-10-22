package com.mozzarella.role;

/** Tracks actual deaths rather than a target's game mode immediately after a kill request. */
public final class SniperCompensationState {
    private int confirmedKills;
    private boolean ready;

    public void beginShot() {
        confirmedKills = 0;
    }

    public void finishShot() {
        ready = confirmedKills == 0;
    }

    /** Also handles deaths reported after finishShot, and kills made with other weapons. */
    public void confirmKill() {
        confirmedKills++;
        ready = false;
    }

    public void consume() {
        ready = false;
    }

    public boolean isReady() {
        return ready;
    }
}
