package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class MeleeBaseDamageResolver {
    private static final double TWO_HANDED_PENALTY = 1.55;

    public static int twoHand(int s, double b, double mt, int er, int eq) {
        return BaseDamageFormula.twoHand(s, 9.6 * mt + b, 4.8 * mt + 0.5 * b, er, eq);
    }

    public static int dualWield(int s, double b, double mt, double ot, int er, int eq) {
        return mainhandOnly(s, b, mt, er, eq)
                + BaseDamageFormula.offhand(s, 9.6 * ot + b, er, eq);
    }

    public static int mainhandOnly(int s, double b, double mt, int er, int eq) {
        return BaseDamageFormula.mainhand(s, 9.6 * mt + b, er, eq);
    }

    /**
     * The tier a melee weapon hits like when the player's boosted Strength is below its tier. It loses up to 25% of its
     * damage, in proportion to the missing levels and rounded up to a whole percent. A two-handed weapon loses 1.55
     * times that percentage.
     * <p>
     * Worked out from the in-game readings in {@code CalculationBaseAbilityDamageTests}. No published source is known.
     *
     * @param tier weapon tier before Shard of Genesis, whose bonus isn't reduced
     */
    public static double effectiveTier(int tier, int strength, boolean twoHanded) {
        if (strength >= tier) {
            return tier;
        }

        double lostPercent = Math.ceilDiv(25 * (tier - strength), tier);
        if (twoHanded) lostPercent *= TWO_HANDED_PENALTY;
        return tier * (1 - lostPercent / 100);
    }
}
