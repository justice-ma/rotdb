package com.rotdb.calculation.domain.resolvers.baseAbilityDamage;

import com.rotdb.calculation.calculator.EquilibriumCalc;
import com.rotdb.calculation.calculator.EruptiveCalc;

/**
 * The rounding shared by every combat style's base ability damage.
 * <p>
 * The game works in whole numbers: it rounds the level part, floors the gear part, and applies perks to each hand
 * separately before halving the off-hand. The order comes from the in-game readings in
 * {@code CalculationBaseAbilityDamageTests}. The RuneScape Wiki's formula has the same shape but floors the level part,
 * which is 1 too low for the main-hand-only readings.
 */
final class BaseDamageFormula {
    /** Keeps floating-point error (1211.9999999) from flooring a whole number to the one below it. */
    private static final double FLOATING_POINT_MARGIN = 1e-9;

    private BaseDamageFormula() {}

    /** @param gear weapon tier part plus style bonus, unrounded */
    static int mainhand(int level, double gear, int er, int eq) {
        return applyPerks(levelDamage(level) + floor(gear), er, eq);
    }

    /** @param gear the off-hand's tier part plus style bonus, unrounded and not yet halved */
    static int offhand(int level, double gear, int er, int eq) {
        return mainhand(level, gear, er, eq) / 2;
    }

    /** @param gear weapon tier part plus style bonus, unrounded and already multiplied by 1.5 */
    static int twoHand(int level, double gear, int er, int eq) {
        int levelDamage = levelDamage(level);
        return applyPerks(levelDamage + levelDamage / 2 + floor(gear), er, eq);
    }

    private static int levelDamage(int level) {
        return (int) Math.round(145 * 2.5 * (Math.log(1 + (0.6 * (level / 145.0))) / Math.log(1.6)));
    }

    private static int applyPerks(int damage, int er, int eq) {
        return floor(EruptiveCalc.Calc(EquilibriumCalc.Calc(damage, eq), er));
    }

    private static int floor(double value) {
        return (int) Math.floor(value + FLOATING_POINT_MARGIN);
    }
}
