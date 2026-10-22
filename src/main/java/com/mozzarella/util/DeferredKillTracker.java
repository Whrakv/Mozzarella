package com.mozzarella.util;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.UnaryOperator;

/** Per-request completion, independent of whether the host runs a death inline or queues it. */
public final class DeferredKillTracker<K> {
    public record Outcome(boolean confirmed, int income) {}

    private final ThreadLocal<Request> submitting = new ThreadLocal<>();
    private final ThreadLocal<Request> running = new ThreadLocal<>();

    private final class Request {
        final K victim;
        final UnaryOperator<Runnable> scope;
        final Consumer<Outcome> completion;
        boolean bound, confirmed, completed;
        Request(K victim, UnaryOperator<Runnable> scope, Consumer<Outcome> completion) {
            this.victim = victim;
            this.scope = scope;
            this.completion = completion;
        }
        void complete(int income) {
            if (completed) return;
            completed = true;
            completion.accept(new Outcome(confirmed, income));
        }
    }

    public void submit(K victim, Runnable dispatch, UnaryOperator<Runnable> scope,
            Consumer<Outcome> completion) {
        Request request = new Request(victim, scope, completion);
        Request previous = submitting.get();
        submitting.set(request);
        try {
            dispatch.run();
        } finally {
            restore(submitting, previous);
            // Invalid/offline victims can be rejected before the host even schedules a task.
            if (!request.bound) request.complete(0);
        }
    }

    /** Must also wrap untracked requests: a nested unrelated death must not borrow its parent. */
    public Runnable bind(K victim, Runnable task, IntSupplier balance) {
        Request candidate = submitting.get();
        Request request = candidate != null && !candidate.bound && Objects.equals(candidate.victim, victim)
                ? candidate : null;
        if (request != null) request.bound = true;
        return () -> {
            Request previous = running.get();
            restore(running, request);
            int before = request == null ? 0 : balance.getAsInt();
            try {
                if (request == null) task.run();
                else request.scope.apply(task).run();
            } finally {
                int income = request == null ? 0 : balance.getAsInt() - before;
                restore(running, previous);
                // After the real host call, including its coin grants and final death event.
                if (request != null) request.complete(income);
            }
        };
    }

    /** Called only by the host's confirmed FINAL_EVENT, never by an attempted-kill hook. */
    public void confirm(K victim) {
        Request request = running.get();
        if (request != null && Objects.equals(request.victim, victim)) request.confirmed = true;
    }

    private static <T> void restore(ThreadLocal<T> local, T previous) {
        if (previous == null) local.remove();
        else local.set(previous);
    }
}
