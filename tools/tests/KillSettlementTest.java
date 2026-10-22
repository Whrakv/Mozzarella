import com.mozzarella.util.DeferredKillTracker;
import com.mozzarella.util.KillRewardBatch;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;

/** Exercises the production scheduler bridge using the host's death -> coins -> FINAL ordering. */
public class KillSettlementTest {
    static int checks;
    static void check(boolean value, String description) {
        checks++;
        if (!value) throw new AssertionError(description);
    }
    static final class Host {
        final DeferredKillTracker<String> tracker = new DeferredKillTracker<>();
        final List<Runnable> queue = new ArrayList<>();
        final Set<String> dead = new HashSet<>(), shields = new HashSet<>();
        final Map<String, Integer> goods = new HashMap<>(), corpses = new HashMap<>();
        int balance;
        boolean inline;
        void kill(String victim) {
            Runnable bound = tracker.bind(victim, () -> {
                if (dead.contains(victim) || shields.remove(victim)) return;
                corpses.put(victim, goods.getOrDefault(victim, 0));
                dead.add(victim);
                balance += 100;
                tracker.confirm(victim);
            }, () -> balance);
            if (inline) bound.run(); else queue.add(bound);
        }
        void request(String victim, Consumer<DeferredKillTracker.Outcome> settled) {
            request(victim, UnaryOperator.identity(), settled);
        }
        void request(String victim, UnaryOperator<Runnable> scope, Consumer<DeferredKillTracker.Outcome> settled) {
            tracker.submit(victim, () -> kill(victim), scope, settled);
        }
        void drain() { while (!queue.isEmpty()) queue.remove(0).run(); }
    }
    public static void main(String[] args) throws Exception {
        for (boolean inline : new boolean[]{false, true}) {
            Host host = new Host(); host.inline = inline;
            AtomicInteger bonuses = new AtomicInteger();
            host.request("neutral", result -> { if (result.confirmed()) bonuses.addAndGet(100); });
            if (!inline) check(bonuses.get() == 0 && !host.dead.contains("neutral"), "no speculative reward");
            host.drain();
            check(bonuses.get() == 100, "neutral kill pays once in either scheduler");
            host.request("neutral", result -> { if (result.confirmed()) bonuses.addAndGet(100); });
            host.shields.add("shield");
            host.request("shield", result -> { if (result.confirmed()) bonuses.addAndGet(100); });
            host.drain();
            check(bonuses.get() == 100 && !host.dead.contains("shield"), "shield and duplicate death pay nothing");

            // Two actual deaths, one blocked hit; interleaved income is unrelated to this explosion.
            host = new Host(); host.inline = inline;
            Host bank = host;
            KillRewardBatch batch = new KillRewardBatch(60, 100, delta -> bank.balance += delta);
            host.shields.add("protected");
            for (String victim : List.of("one", "protected", "two")) {
                batch.addRequest(); host.request(victim, batch::settle);
            }
            host.balance += 37;
            batch.seal(); host.drain();
            check(host.balance == 137, "cap applies to confirmed deaths without absorbing unrelated income");
            batch.seal();
            check(host.balance == 137, "batch cannot pay twice");

            host = new Host(); host.inline = inline;
            host.goods.put("courier", 3);
            Host courier = host;
            host.request("courier", result -> { if (result.confirmed()) courier.goods.put("courier", 0); });
            if (!inline) check(host.goods.get("courier") == 3, "goods remain until body copy");
            host.drain();
            check(host.corpses.get("courier") == 3 && host.goods.get("courier") == 0,
                    "body retains goods and spectator inventory is cleaned");

            host = new Host(); host.inline = inline;
            boolean[] guard = {false};
            AtomicInteger protectedRuns = new AtomicInteger();
            Host clusters = host;
            UnaryOperator<Runnable> scope = task -> () -> {
                boolean previous = guard[0]; guard[0] = true;
                try { check(guard[0], "chain guard active during actual execution"); protectedRuns.incrementAndGet(); task.run(); }
                finally { guard[0] = previous; }
            };
            host.request("clusterA", scope, result -> check(!guard[0], "guard restored before callback"));
            host.request("clusterB", scope, result -> {});
            check(!guard[0], "unrelated attacks do not inherit queued chain immunity");
            clusters.drain();
            check(protectedRuns.get() == 2 && !guard[0], "both delayed children retain and restore scope");

            host = new Host(); host.inline = inline;
            host.shields.add("echoBlocked");
            AtomicInteger echoCoins = new AtomicInteger();
            KillRewardBatch echoes = new KillRewardBatch(20, 0, echoCoins::addAndGet);
            // Root victim is already confirmed by the death event.
            echoes.addRequest(); echoes.settle(new DeferredKillTracker.Outcome(true, 0));
            for (String victim : List.of("echoDead", "echoBlocked")) {
                echoes.addRequest(); host.request(victim,
                        result -> echoes.settle(new DeferredKillTracker.Outcome(result.confirmed(), 0)));
            }
            echoes.seal(); host.drain();
            check(echoCoins.get() == 40, "echo rewards root and confirmed child, never protected child");
        }

        DeferredKillTracker<String> tracker = new DeferredKillTracker<>();
        AtomicInteger completions = new AtomicInteger();
        tracker.submit("offline", () -> {}, UnaryOperator.identity(), result -> {
            check(!result.confirmed() && result.income() == 0, "unscheduled request is canceled"); completions.incrementAndGet();
        });
        check(completions.get() == 1, "unscheduled request completes exactly once");

        // A nested foreign request may even report the same victim; it cannot confirm its parent.
        tracker.submit("parent", () -> tracker.bind("parent", () -> {
            tracker.bind("foreign", () -> tracker.confirm("parent"), () -> 0).run();
        }, () -> 0).run(), UnaryOperator.identity(), result -> check(!result.confirmed(), "foreign scope is empty"));
        tracker.submit("parent", () -> tracker.bind("parent", () -> {
            tracker.bind("foreign", () -> {}, () -> 0).run();
            tracker.confirm("parent");
        }, () -> 0).run(), UnaryOperator.identity(), result -> check(result.confirmed(), "nested task restores parent scope"));

        List<Runnable> pending = new ArrayList<>();
        List<String> settled = new ArrayList<>();
        for (String key : List.of("first", "second")) {
            tracker.submit(key, () -> pending.add(tracker.bind(key, () -> tracker.confirm(key), () -> 0)),
                    UnaryOperator.identity(), result -> { if (result.confirmed()) settled.add(key); });
        }
        pending.get(1).run(); pending.get(0).run();
        check(settled.equals(List.of("second", "first")), "out of order requests keep exact identities");

        Host sameVictim = new Host();
        sameVictim.shields.add("shared");
        Map<String, Boolean> results = new HashMap<>();
        sameVictim.request("shared", result -> results.put("first", result.confirmed()));
        sameVictim.request("shared", result -> results.put("second", result.confirmed()));
        sameVictim.queue.remove(1).run(); sameVictim.drain();
        check(!results.get("second") && results.get("first"), "same victim requests do not share outcomes");
        sameVictim.dead.remove("shared");
        sameVictim.request("shared", result -> check(result.confirmed(), "revival permits a new confirmed death"));
        sameVictim.drain();

        // Production nests this tracker inside Rien's exact original attack scope.
        var rien = new com.mozzarella.role.rien.DeferredAttackContext<String>();
        List<Runnable> combined = new ArrayList<>();
        rien.set("originalAttack");
        tracker.submit("rienVictim", () -> combined.add(rien.capture(tracker.bind("rienVictim", () -> {
            check("originalAttack".equals(rien.get()), "both bridges retain Rien attack during death");
            tracker.confirm("rienVictim");
        }, () -> 0))), UnaryOperator.identity(), result -> check(result.confirmed(), "generic result coexists with Rien scope"));
        rien.remove(); combined.getFirst().run();
        check(rien.get() == null, "combined bridges restore both contexts");

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            List<Runnable> work = new ArrayList<>();
            tracker.submit("worker", () -> work.add(tracker.bind("worker", () -> tracker.confirm("worker"), () -> 0)),
                    UnaryOperator.identity(), result -> check(result.confirmed(), "cross thread captured request"));
            executor.submit(work.getFirst()).get();
            tracker.submit("next", () -> work.add(tracker.bind("next", () -> {}, () -> 0)),
                    UnaryOperator.identity(), result -> check(!result.confirmed(), "worker context cleaned"));
            executor.submit(work.getLast()).get();
        } finally { executor.shutdownNow(); }

        boolean[] guard = {false};
        try {
            tracker.submit("throwing", () -> tracker.bind("throwing", () -> { throw new IllegalStateException("test"); }, () -> 0).run(),
                    task -> () -> { guard[0] = true; try { task.run(); } finally { guard[0] = false; } },
                    result -> check(!result.confirmed(), "throwing request does not invent death"));
            throw new AssertionError("exception was swallowed");
        } catch (IllegalStateException expected) {
            check(!guard[0], "exception restores execution guard");
        }
        System.out.println("KillSettlementTest: " + checks + " checks passed");
    }
}
