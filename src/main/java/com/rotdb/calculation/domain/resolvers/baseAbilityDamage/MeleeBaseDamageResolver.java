package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class MeleeBaseDamageResolver {
    public static int twoHand(int s, double b, int mt, int er, int eq) {
        return BaseDamageFormula.twoHand(s, 9.6 * Math.min(mt, s) + 4.8 * mt + 1.5 * b, er, eq);
    }

    public static int dualWield(int s, double b, int mt, int ot, int er, int eq) {
        return mainhandOnly(s, b, mt, er, eq)
                + BaseDamageFormula.offhand(s, 9.6 * Math.min(ot, s) + b, er, eq);
    }

    public static int mainhandOnly(int s, double b, int mt, int er, int eq) {
        return BaseDamageFormula.mainhand(s, 9.6 * Math.min(mt, s) + b, er, eq);
    }
    // Damage output is low when tier is greater than strength ** ASSUME TIER IS ALWAYS LESS THAN OR EQUAL TO STR **
    // TODO: Try to find a fix, contact Akritia if required
}
