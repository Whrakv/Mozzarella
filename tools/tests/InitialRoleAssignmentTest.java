import com.mozzarella.util.InitialRoleAssignment;

public final class InitialRoleAssignmentTest {
    public static void main(String[] args) throws Exception {
        Object first = new Object(), second = new Object();
        if (InitialRoleAssignment.isAssigning(first)) throw new AssertionError();
        InitialRoleAssignment.run(first, () -> {
            if (!InitialRoleAssignment.isAssigning(first) || InitialRoleAssignment.isAssigning(second)) throw new AssertionError();
            InitialRoleAssignment.run(second, () -> {
                if (!InitialRoleAssignment.isAssigning(second) || InitialRoleAssignment.isAssigning(first)) throw new AssertionError();
            });
            if (!InitialRoleAssignment.isAssigning(first)) throw new AssertionError();
        });
        if (InitialRoleAssignment.isAssigning(first)) throw new AssertionError();
        try { InitialRoleAssignment.run(first, () -> { throw new IllegalStateException(); }); }
        catch (IllegalStateException expected) { }
        if (InitialRoleAssignment.isAssigning(first)) throw new AssertionError();
        java.util.concurrent.atomic.AtomicBoolean leaked = new java.util.concurrent.atomic.AtomicBoolean();
        Thread thread = new Thread(() -> leaked.set(InitialRoleAssignment.isAssigning(first)));
        InitialRoleAssignment.run(first, () -> { thread.start(); try { thread.join(); } catch (InterruptedException ex) { throw new RuntimeException(ex); } });
        if (leaked.get()) throw new AssertionError("scope leaked across threads");
        System.out.println("Initial role assignment scope checks passed");
    }
}
