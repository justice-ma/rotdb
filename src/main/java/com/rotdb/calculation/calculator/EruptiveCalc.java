package com.rotdb.calculation.calculator;

public class EruptiveCalc {
    public static double Calc(double base, int er) {
        return base * (1 + 0.005 * er);
    }
}
