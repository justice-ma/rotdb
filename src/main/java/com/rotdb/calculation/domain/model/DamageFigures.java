package com.rotdb.calculation.domain.model;

import com.rotdb.calculation.domain.model.context.DamageContext;

/** An ability's lowest, highest and average damage: overall, when every hit critically strikes, and when none does. */
public record DamageFigures(int min, int max, int avg, int critMin, int critMax, int critAvg,
                            int nonCritMin, int nonCritMax, int nonCritAvg) {
    public static final DamageFigures NONE = new DamageFigures(0, 0, 0, 0, 0, 0, 0, 0, 0);

    public static DamageFigures of(DamageContext damage) {
        return new DamageFigures(
                damage.getCurrentMin(), damage.getCurrentMax(), damage.getCurrentDamage(),
                damage.getCritMin(), damage.getCritMax(), damage.getCritDamage(),
                damage.getNonCritMin(), damage.getNonCritMax(), damage.getNonCritDamage());
    }

    public static DamageFigures of(DamageResult result) {
        return new DamageFigures(
                result.getTotalMinDamage(), result.getTotalMaxDamage(), result.getTotalAvgDamage(),
                result.getTotalMinCrit(), result.getTotalMaxCrit(), result.getTotalAvgCrit(),
                result.getTotalMinNonCrit(), result.getTotalMaxNonCrit(), result.getTotalAvgNonCrit());
    }

    public DamageFigures minus(DamageFigures other) {
        return new DamageFigures(min - other.min, max - other.max, avg - other.avg,
                critMin - other.critMin, critMax - other.critMax, critAvg - other.critAvg,
                nonCritMin - other.nonCritMin, nonCritMax - other.nonCritMax, nonCritAvg - other.nonCritAvg);
    }
}
