package com.rotdb.calculation.calculator;

public class EruptiveCalc {
    /** The share of base damage Eruptive adds: 0.01 for rank 2. */
    public static double bonus(int er) {
        return 0.005 * er;
    }
}
