package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class MagicBaseDamageResolver {
    public static int twoHand(int m, double b, double mt, int er, double sp, int eq) {
        double tier = Math.min(mt, sp);
        return BaseDamageFormula.twoHand(m, 9.6 * tier + b, 4.8 * tier + 0.5 * b, er, eq);
    }

    public static int dualWield(int m, double b, double mt, double ot, int er, double sp, int eq) {
        return mainhandOnly(m, b, mt, er, sp, eq)
                + BaseDamageFormula.offhand(m, 9.6 * Math.min(ot, sp) + b, er, eq);
    }

    public static int mainhandOnly(int m, double b, double mt, int er, double sp, int eq) {
        return BaseDamageFormula.mainhand(m, 9.6 * Math.min(mt, sp) + b, er, eq);
    }
}
