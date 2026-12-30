package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class MagicBaseDamageResolver {
    public static int twoHand(int m, double b, int mt, int er, double sp, int eq) {
        return BaseDamageFormula.twoHand(m, 14.4 * Math.min(mt, sp) + 1.5 * b, er, eq);
    }

    public static int dualWield(int m, double b, int mt, int ot, int er, double sp, int eq) {
        return mainhandOnly(m, b, mt, er, sp, eq)
                + BaseDamageFormula.offhand(m, 9.6 * Math.min(ot, sp) + b, er, eq);
    }

    public static int mainhandOnly(int m, double b, int mt, int er, double sp, int eq) {
        return BaseDamageFormula.mainhand(m, 9.6 * Math.min(mt, sp) + b, er, eq);
    }
}
