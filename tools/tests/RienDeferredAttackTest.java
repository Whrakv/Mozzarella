package com.mozzarella.role.rien;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

/** Replays the callback ordering introduced by SRE 4.5, without starting Minecraft. */
public final class RienDeferredAttackTest {
    private record Attack(String target, int weapon, int orderWeapon, Set<String> killed) {
        Attack(String target, int weapon, int orderWeapon) {
            this(target, weapon, orderWeapon, new HashSet<>());
        }
    }

    public static void main(String[] args) throws Exception {
        // Reproduce the regression: a queued callback cannot read a cleared ThreadLocal.
        ThreadLocal<Attack> oldContext = new ThreadLocal<>();
        oldContext.set(new Attack("A", RienRules.KNIFE, RienRules.KNIFE));
        Runnable oldDeath = () -> check(RienRules.killKarma(true, oldContext.get() != null,
                false, 7, 7, 10) == 7, "Old ordering must reproduce the erroneous +7");
        oldContext.remove();
        oldDeath.run();

        DeferredAttackContext<Attack> context = new DeferredAttackContext<>();
        List<Runnable> pending = new ArrayList<>();
        List<Integer> karma = new ArrayList<>();
        List<Integer> bonus = new ArrayList<>();
        for (int weapon = 0; weapon < 5; weapon++) {
            Attack attack = new Attack("target-" + weapon, weapon, weapon);
            context.set(attack);
            pending.add(context.capture(() -> {
                check(context.get() == attack, "Each death must retain its own attack");
                boolean target = context.get().target.equals(attack.target);
                boolean correct = context.get().weapon == context.get().orderWeapon;
                karma.add(RienRules.killKarma(target, correct, false, 7, 7, 10));
                bonus.add(RienRules.bonus(target, correct, false));
            }));
            context.remove();
        }
        // Settle in reverse order, after every original attack has left its scope.
        for (int i = pending.size() - 1; i >= 0; i--) pending.get(i).run();
        check(karma.equals(List.of(0, 0, 0, 0, 0)), "All five deferred correct weapons must add zero karma");
        check(bonus.equals(List.of(50, 50, 50, 50, 50)), "Deferred rewards must not be lost");
        check(context.get() == null, "Deferred work must clean up its context");

        Attack shot = new Attack("A", RienRules.REVOLVER, RienRules.REVOLVER);
        context.set(shot);
        Runnable wrongTarget = context.capture(() -> check(
                RienRules.killKarma(false, context.get().weapon == context.get().orderWeapon,
                        false, 7, 7, 10) == 7,
                "Wrong target with correct deferred weapon must add 7, not 10"));
        Runnable firstDeath = context.capture(() -> check(context.get().killed.add("A"), "First death settles"));
        Runnable duplicateDeath = context.capture(() -> check(!context.get().killed.add("A"), "Duplicate death is ignored"));
        context.remove();
        wrongTarget.run();
        firstDeath.run();
        duplicateDeath.run();

        Attack laterShot = new Attack("A", RienRules.KNIFE, RienRules.KNIFE);
        context.set(laterShot);
        context.capture(() -> check(context.get().killed.add("A"),
                "Revival and a new attack must not be suppressed by a two-second timer")).run();
        context.remove();

        Runnable foreignDeath = context.capture(() -> check(context.get() == null,
                "Unrelated kills cannot borrow the latest staff weapon"));
        context.set(shot);
        foreignDeath.run();
        check(context.get() == shot, "Nested foreign work must restore the caller");
        context.remove();

        context.set(shot);
        Runnable failedCallback = context.capture(() -> { throw new IllegalStateException("test"); });
        context.set(laterShot);
        try {
            failedCallback.run();
            throw new AssertionError("Expected callback failure");
        } catch (IllegalStateException expected) {
            check(context.get() == laterShot, "Exception paths must restore the previous attack");
        }
        context.remove();

        context.set(shot);
        Runnable otherThread = context.capture(() -> check(context.get() == shot,
                "A server-thread handoff must carry the attack, not the submitting thread's local"));
        context.remove();
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(otherThread).get();
            check(executor.submit(() -> context.get() == null).get(), "Worker must not retain attack context");
        }
        System.out.println("Rien deferred attack regression checks passed: original +7 reproduced; "
                + "five forms, reordered callbacks, reward, wrong target, dedupe, revival, foreign kills, exceptions, thread handoff.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
