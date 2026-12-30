package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class RangedBaseDamageResolver {
    public static int twoHand(int r, double b, int mt, int er, double a, int eq) {
        return BaseDamageFormula.twoHand(r, 14.4 * Math.min(mt, a) + 1.5 * b, er, eq);
    }

    public static int dualWield(int r, double b, int mt, int ot, int er, double a, int eq) {
        return mainhandOnly(r, b, mt, er, a, eq)
                + BaseDamageFormula.offhand(r, 9.6 * Math.min(ot, a) + b, er, eq);
    }

    public static int mainhandOnly(int r, double b, int mt, int er, double a, int eq) {
        return BaseDamageFormula.mainhand(r, 9.6 * Math.min(mt, a) + b, er, eq);
    }
}
