package com.mozzarella.role.rien;

import java.util.Arrays;

/** Pure rules shared by the server implementation and regression checks. */
public final class RienRules {
    public static final int KNIFE = 0, REVOLVER = 1, SHOTGUN = 2, GRENADE = 3, SCYTHE = 4, SPOON = 5;
    private RienRules() {}

    public static double[] weights(int karma, boolean liberated, boolean furiosoUnlocked,
            int[] base, int[] perKarma, int last, int repeat) {
        double[] result = new double[5];
        int offset = liberated || furiosoUnlocked ? 2 : 0;
        int count = liberated || furiosoUnlocked ? 4 : 2;
        for (int i = 0; i < count; i++)
            result[i] = Math.max(0, base[offset + i] + (double) perKarma[offset + i] * karma);
        double sum = Arrays.stream(result).sum();
        // An all-zero custom pool falls back to equal weights within the unlocked pool.
        if (sum == 0) {
            Arrays.fill(result, 0, count, 1);
            sum = count;
        }
        double scythe = furiosoUnlocked ? Math.clamp(base[6] + (double) perKarma[6] * karma, 0, 100) : 0;
        for (int i = 0; i < count; i++) result[i] = result[i] / sum * (100 - scythe);
        result[SCYTHE] = scythe;
        if (repeat >= 2 && last >= 0 && last < result.length) result[last] = 0;
        sum = Arrays.stream(result).sum();
        if (sum == 0) {
            for (int i = 0; i < (furiosoUnlocked ? 5 : count); i++)
                if (repeat < 2 || i != last) result[i] = 1;
            sum = Arrays.stream(result).sum();
        }
        for (int i = 0; i < result.length; i++) result[i] /= sum;
        return result;
    }

    public static int draw(double[] probabilities, double random) {
        double remaining = Math.clamp(random, 0, Math.nextDown(1.0));
        int fallback = KNIFE;
        for (int i = 0; i < probabilities.length; i++) {
            if (probabilities[i] <= 0) continue;
            fallback = i;
            remaining -= probabilities[i];
            if (remaining < 0) return i;
        }
        return fallback;
    }

    public static int killKarma(boolean correctTarget, boolean correctWeapon, boolean furioso,
            int wrongTarget, int wrongWeapon, int bothWrong) {
        if (furioso || (correctTarget && correctWeapon)) return 0;
        return Math.max(0, !correctTarget && !correctWeapon ? bothWrong
                : !correctTarget ? wrongTarget : wrongWeapon);
    }
    public static int bonus(boolean correctTarget, boolean correctWeapon, boolean furioso) {
        return !furioso && correctTarget && correctWeapon ? 50 : 0;
    }
}
