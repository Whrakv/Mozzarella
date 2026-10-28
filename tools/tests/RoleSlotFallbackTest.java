import com.mozzarella.util.RoleSlotFallback;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class RoleSlotFallbackTest {
    private record Role(String name, int slots) { }
    private static final Role BASE = new Role("base", 1);
    private static final Role SPECIAL = new Role("special", 1);
    private static final Role DOUBLE = new Role("two-slot", 2);
    private static final Role ZERO = new Role("zero-slot", 0);
    private static int checks;

    private static List<Role> fill(List<Role> selected, int requested, boolean enabled) {
        return RoleSlotFallback.fill(selected, requested, BASE, Role::slots, () -> enabled);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        check(fill(List.of(), 1, true).equals(List.of(BASE)), "empty killer pool gets a base killer");
        check(fill(List.of(), 2, true).equals(List.of(BASE, BASE)), "all missing team slots are filled");
        List<Role> original = List.of(SPECIAL);
        check(fill(original, 2, true).equals(List.of(SPECIAL, BASE)), "partial team draw is preserved");
        check(original.equals(List.of(SPECIAL)), "the original immutable draw is unchanged");
        check(fill(original, 1, true) == original, "complete draws are returned untouched");
        check(fill(List.of(DOUBLE), 2, true).equals(List.of(DOUBLE)), "two-slot role must not overfill team");
        check(fill(List.of(DOUBLE), 3, true).equals(List.of(DOUBLE, BASE)), "only residual seats get base roles");
        check(fill(List.of(ZERO), 1, true).equals(List.of(ZERO)), "zero-slot role awaits host replacement");
        List<Role> zeroAndMissing = new ArrayList<>(fill(List.of(ZERO), 2, true));
        zeroAndMissing.addAll(fill(List.of(), 1, true));
        check(zeroAndMissing.equals(List.of(ZERO, BASE, BASE)), "host zero-slot redraw fills once, not twice");
        check(fill(List.of(), 2, false).isEmpty(), "disabled base role never bypasses bans");
        check(fill(original, 2, false) == original, "disabled fallback keeps existing specialists");
        check(fill(List.of(), 0, true).isEmpty(), "no assigned quota creates no roles");
        check(fill(List.of(), -1, true).isEmpty(), "negative quota creates no roles");
        check(fill(List.of(DOUBLE, DOUBLE), 1, true).size() == 2, "never remove host-selected roles");
        BooleanSupplier forbiddenCheck = () -> { throw new AssertionError("unnecessary disable check"); };
        check(RoleSlotFallback.fill(original, 1, BASE, Role::slots, forbiddenCheck) == original,
                "normal full draw does not access fallback eligibility");
        check(fill(List.of(DOUBLE, DOUBLE), 3, true).size() == 2, "occupied slots counted across multi-slot roles");
        Role huge = new Role("huge", Integer.MAX_VALUE);
        check(fill(List.of(huge, huge), 3, true).size() == 2, "seat sum cannot overflow into false vacancy");
        // Ordinary 6-/12-player games: only the two team quotas get basic roles;
        // the existing host civilian fill is still responsible for every other player.
        for (int players : new int[] {6, 12}) {
            int killerQuota = players == 6 ? 1 : 2;
            int vigilanteQuota = 1;
            int killers = fill(List.of(), killerQuota, true).size();
            int vigilantes = fill(List.of(), vigilanteQuota, true).size();
            int civilians = players - killers - vigilantes;
            check(killers == killerQuota && vigilantes == vigilanteQuota && civilians > 0,
                    "base-only round keeps distinct teams at " + players + " players");
        }
        System.out.println("RoleSlotFallbackTest: " + checks + " checks passed");
    }
}
