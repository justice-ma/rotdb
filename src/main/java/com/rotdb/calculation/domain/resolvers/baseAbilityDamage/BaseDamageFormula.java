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

    /**
     * A two-handed weapon counts one and a half times. The extra half is rounded down on its own, before perks.
     *
     * @param gear     weapon tier part plus style bonus, unrounded
     * @param halfGear the extra half of the gear part, unrounded
     */
    static int twoHand(int level, double gear, double halfGear, int er, int eq) {
        int levelDamage = levelDamage(level);
        return applyPerks(levelDamage + levelDamage / 2 + floor(gear) + floor(halfGear), er, eq);
    }

    private static int levelDamage(int level) {
        return (int) Math.round(145 * 2.5 * (Math.log(1 + (0.6 * (level / 145.0))) / Math.log(1.6)));
    }

    /** Eruptive and Equilibrium add together instead of multiplying each other. */
    private static int applyPerks(int damage, int er, int eq) {
        return floor(damage * (1 + EruptiveCalc.bonus(er) + EquilibriumCalc.bonus(eq)));
    }

    private static int floor(double value) {
        return (int) Math.floor(value + FLOATING_POINT_MARGIN);
    }
}
