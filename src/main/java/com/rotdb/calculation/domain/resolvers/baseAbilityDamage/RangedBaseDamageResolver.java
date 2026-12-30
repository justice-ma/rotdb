package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class RangedBaseDamageResolver {
    public static int twoHand(int r, double b, double mt, int er, double a, int eq) {
        double tier = Math.min(mt, a);
        return BaseDamageFormula.twoHand(r, 9.6 * tier + b, 4.8 * tier + 0.5 * b, er, eq);
    }

    public static int dualWield(int r, double b, double mt, double ot, int er, double a, int eq) {
        return mainhandOnly(r, b, mt, er, a, eq)
                + BaseDamageFormula.offhand(r, 9.6 * Math.min(ot, a) + b, er, eq);
    }

    public static int mainhandOnly(int r, double b, double mt, int er, double a, int eq) {
        return BaseDamageFormula.mainhand(r, 9.6 * Math.min(mt, a) + b, er, eq);
    }
}
