package com.rotdb.calculation.calculator;

public class EquilibriumCalc {
    /** The share of base damage Equilibrium adds: 0.14 for rank 4. */
    public static double bonus(int eq) {
        return eq > 0 ? 0.06 + eq / 50.0 : 0;
    }
}
