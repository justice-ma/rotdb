package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

public class NecromancyBaseDamageResolver {
    public static int dualWield(int n, double b, double mt, double ot, int er, int eq) {
        return mainhandOnly(n, b, mt, er, eq)
                + BaseDamageFormula.offhand(n, 9.6 * ot + b, er, eq);
    }

    public static int mainhandOnly(int n, double b, double mt, int er, int eq) {
        return BaseDamageFormula.mainhand(n, 9.6 * mt + b, er, eq);
    }
}
