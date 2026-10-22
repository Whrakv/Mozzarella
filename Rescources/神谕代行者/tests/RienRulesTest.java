package com.mozzarella.role.rien;

import java.util.Arrays;
import java.util.Random;

/** Standalone assertions; no extra runtime or test-library dependency is needed. */
public final class RienRulesTest {
    private static final int[] BASE = {55, 45, 20, 30, 30, 20, 30};
    private static final int[] SLOPE = {1, -1, 1, 1, -1, -1, -1};
    private static void check(boolean ok, String detail) { if (!ok) throw new AssertionError(detail); }
    private static void close(double expected, double actual) { check(Math.abs(expected - actual) < 1e-10, expected + " != " + actual); }
    public static void main(String[] args) {
        for (int karma = 0; karma < 20; karma++) {
            double[] two = RienRules.weights(karma, false, false, BASE, SLOPE, -1, 0);
            close((55 + karma) / 100.0, two[0]); close((45 - karma) / 100.0, two[1]);
            double[] four = RienRules.weights(karma, true, false, BASE, SLOPE, -1, 0);
            double[] five = RienRules.weights(karma, false, true, BASE, SLOPE, -1, 0);
            close((30 - karma) / 100.0, five[4]);
            for (int i = 0; i < 4; i++) close(four[i] * (70 + karma) / 100.0, five[i]);
            close(1, Arrays.stream(five).sum());
            for (int forbidden = 0; forbidden < 5; forbidden++) {
                double[] limited = RienRules.weights(karma, true, true, BASE, SLOPE, forbidden, 2);
                close(0, limited[forbidden]); close(1, Arrays.stream(limited).sum());
                for (int i = 0; i < 5; i++) if (i != forbidden) close(five[i] / (1 - five[forbidden]), limited[i]);
            }
        }
        Random rng = new Random(782854);
        int last = -1, repeat = 0;
        for (int i = 0; i < 100000; i++) {
            int drawn = RienRules.draw(RienRules.weights(i % 20, i > 100, i > 500, BASE, SLOPE, last, repeat), rng.nextDouble());
            repeat = drawn == last ? repeat + 1 : 1; last = drawn;
            check(repeat <= 2, "three repeated directives");
        }
        double[] degenerate = RienRules.weights(19, false, true, new int[]{0,0,0,0,0,0,100}, new int[7], 4, 2);
        close(0, degenerate[4]); for (int i = 0; i < 4; i++) close(.25, degenerate[i]);
        double[] negative = RienRules.weights(19, true, true, new int[7], new int[]{-100,-100,-100,-100,-100,-100,-100}, 0, 2);
        close(1, Arrays.stream(negative).sum()); close(0, negative[0]);
        for (boolean target : new boolean[]{false,true}) for (boolean weapon : new boolean[]{false,true}) {
            int expected = target && weapon ? 0 : !target && !weapon ? 10 : 7;
            check(RienRules.killKarma(target, weapon, false, 7, 7, 10) == expected, "7/7/10 karma matrix");
            check(RienRules.killKarma(target, weapon, true, 7, 7, 10) == 0, "Furioso karma");
            check(RienRules.bonus(target, weapon, true) == 0, "Furioso bonus must be zero");
            check(RienRules.bonus(target, weapon, false) == (target && weapon ? 50 : 0), "bonus matrix");
        }
        check(RienRules.killKarma(false, true, false, 3, 8, 12) == 3, "custom wrong target");
        check(RienRules.killKarma(true, false, false, 3, 8, 12) == 8, "custom wrong weapon");
        check(RienRules.killKarma(false, false, false, 3, 8, 12) == 12, "both wrong is independent");
        check(RienRules.killKarma(false, false, false, 7, 7, -1) == 0, "negative penalty clamps");
        System.out.println("PASS: default probabilities at all 20 karma values; five-weapon exclusion/renormalization; 100,000 draws; degenerate configuration; reward/penalty matrix.");
    }
}
