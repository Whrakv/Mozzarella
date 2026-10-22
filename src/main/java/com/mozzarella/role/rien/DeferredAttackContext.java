package com.mozzarella.role.rien;

/** Carries one attack's context through deferred work without consulting a later attack. */
public final class DeferredAttackContext<T> {
    private final ThreadLocal<T> local = new ThreadLocal<>();

    public T get() { return local.get(); }
    public void set(T value) { local.set(value); }
    public void remove() { local.remove(); }

    public Runnable capture(Runnable task) {
        T captured = local.get();
        // Capture absence too: unrelated work must not inherit another callback's context.
        return () -> {
            T previous = local.get();
            if (captured == null) local.remove(); else local.set(captured);
            try {
                task.run();
            } finally {
                if (previous == null) local.remove(); else local.set(previous);
            }
        };
    }
}
