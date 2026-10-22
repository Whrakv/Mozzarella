package com.mozzarella.util;

import java.util.function.IntConsumer;

/** Replaces only this explosion's attributable kill income, after all its requests settle. */
public final class KillRewardBatch {
    private final int perKill, cap;
    private final IntConsumer adjustment;
    private int pending, kills, income;
    private boolean sealed, completed;

    public KillRewardBatch(int perKill, int cap, IntConsumer adjustment) {
        this.perKill = perKill;
        this.cap = cap;
        this.adjustment = adjustment;
    }

    public void addRequest() { pending++; }

    public void settle(DeferredKillTracker.Outcome outcome) {
        if (outcome.confirmed()) kills++;
        income += outcome.income();
        pending--;
        finishIfReady();
    }

    public void seal() { sealed = true; finishIfReady(); }

    private void finishIfReady() {
        if (!sealed || pending != 0 || completed) return;
        completed = true;
        int reward = kills * perKill;
        if (cap > 0) reward = Math.min(reward, cap);
        int delta = reward - income;
        if (delta != 0) adjustment.accept(delta);
    }
}
